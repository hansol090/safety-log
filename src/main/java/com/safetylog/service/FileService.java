package com.safetylog.service;

import com.safetylog.dto.FileUploadResponse;
import com.safetylog.entity.StoredFile;
import com.safetylog.entity.User;
import com.safetylog.exception.CustomException;
import com.safetylog.exception.ErrorCode;
import com.safetylog.file.FileStorage;
import com.safetylog.file.ImageType;
import com.safetylog.repository.StoredFileRepository;
import com.safetylog.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

// 이미지 업로드·내려주기·정리
@Service
public class FileService {

    private static final Logger log = LoggerFactory.getLogger(FileService.class);

    // 한 장 최대 크기 5MB (Spring multipart·Nginx 설정도 이보다 크게 맞춤)
    public static final long MAX_SIZE = 5 * 1024 * 1024;

    // 주소로 들어온 저장 이름 형식: UUID + 허용 확장자만 (경로 조작 문자는 처음부터 거부)
    private static final Pattern KEY_PATTERN =
            Pattern.compile("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(png|jpg|gif|webp)$");

    private final StoredFileRepository storedFileRepository;
    private final UserRepository userRepository;
    private final FileStorage fileStorage;
    private final Clock clock;

    public FileService(StoredFileRepository storedFileRepository, UserRepository userRepository,
                       FileStorage fileStorage, Clock clock) {
        this.storedFileRepository = storedFileRepository;
        this.userRepository = userRepository;
        this.fileStorage = fileStorage;
        this.clock = clock;
    }

    // 이미지 업로드: 크기 확인 → 앞부분으로 종류 판별 → 무작위 이름으로 저장 → 정보 기록
    @Transactional
    public FileUploadResponse upload(Long userId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new CustomException(ErrorCode.FILE_EMPTY);
        }
        if (file.getSize() > MAX_SIZE) {
            throw new CustomException(ErrorCode.FILE_TOO_LARGE);
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new CustomException(ErrorCode.FILE_EMPTY);
        }
        // 확장자·Content-Type은 믿지 않고 실제 내용으로 판별
        ImageType type = ImageType.detect(bytes)
                .orElseThrow(() -> new CustomException(ErrorCode.UNSUPPORTED_FILE_TYPE));

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new CustomException(ErrorCode.UNAUTHORIZED));
        // 저장 이름: 사용자가 정한 이름을 쓰지 않음 (경로 조작·이름 충돌·추측 방지)
        String key = UUID.randomUUID() + "." + type.getExtension();

        // 파일 먼저 저장 → 정보 기록 (기록이 실패하면 트랜잭션이 롤백되고, 남은 파일은 정리 작업이 지움)
        fileStorage.save(key, bytes);
        StoredFile stored = storedFileRepository.save(new StoredFile(key, user, cut(file.getOriginalFilename()),
                type.getContentType(), bytes.length, LocalDateTime.now(clock)));
        // ID도 돌려줘야 화면이 점검·조치에 사진을 붙일 수 있음 (처음에는 주소만 줘서 화면에서 붙일 방법이 없었음)
        return new FileUploadResponse(stored.getId(), "/api/files/" + key, cut(file.getOriginalFilename()),
                bytes.length);
    }

    // 이미지 내려주기 (주소를 아는 사람만 볼 수 있음, 형식이 틀리거나 없으면 404)
    @Transactional(readOnly = true)
    public LoadedFile load(String key) {
        if (key == null || !KEY_PATTERN.matcher(key).matches()) {
            throw new CustomException(ErrorCode.FILE_NOT_FOUND);
        }
        StoredFile stored = storedFileRepository.findByFileKey(key)
                .orElseThrow(() -> new CustomException(ErrorCode.FILE_NOT_FOUND));
        byte[] bytes = fileStorage.load(key)
                .orElseThrow(() -> new CustomException(ErrorCode.FILE_NOT_FOUND));
        return new LoadedFile(bytes, stored.getContentType());
    }

    // 원래 파일 이름은 255자까지만 기록
    private static String cut(String name) {
        if (name == null) {
            return null;
        }
        return name.length() > 255 ? name.substring(0, 255) : name;
    }

    // 내려줄 파일 (내용 + 종류)
    public record LoadedFile(byte[] bytes, String contentType) {
    }
}
