package com.safetylog.exception;

import org.springframework.http.HttpStatus;

// 서비스에서 발생할 수 있는 에러 종류를 한곳에 모아 둔 목록 (HTTP 상태 코드 + 사용자에게 보여줄 메시지)
public enum ErrorCode {

    // 400: 요청 값 검증 실패 (@Valid 실패, 깨진 JSON, 잘못된 경로 값 등)
    INVALID_INPUT(HttpStatus.BAD_REQUEST, "입력값이 올바르지 않습니다."),

    // 401: 토큰이 없거나 위조·손상됨
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다."),

    // 403: 로그인은 했지만 역할(관리자·점검자·협력사)상 할 수 없는 작업
    FORBIDDEN(HttpStatus.FORBIDDEN, "이 작업을 할 권한이 없습니다."),

    // 401: 액세스 토큰의 유효 시간(30분)이 지남 → 프론트에서 "다시 로그인" 안내에 사용
    TOKEN_EXPIRED(HttpStatus.UNAUTHORIZED, "로그인이 만료되었습니다. 다시 로그인해 주세요."),

    // 401: 리프레시 토큰이 없거나, 만료됐거나, 이미 쓰였거나(회전됨), 로그아웃으로 폐기됨 → 다시 로그인해야 함
    INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "로그인이 만료되었습니다. 다시 로그인해 주세요."),

    // 401: 이메일 또는 비밀번호 불일치 (어느 쪽이 틀렸는지는 알려주지 않음 → 가입 여부 노출 방지)
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "이메일 또는 비밀번호가 올바르지 않습니다."),

    // 429: 같은 이메일로 로그인을 연달아 실패해 잠시 막힘 (비밀번호를 계속 바꿔 넣어 보는 공격 방지, 잠금 시간은 auth.login.lock-minutes)
    LOGIN_LOCKED(HttpStatus.TOO_MANY_REQUESTS, "로그인을 여러 번 실패했어요. 15분 뒤에 다시 시도해 주세요."),

    // 404: 토큰 속 사용자 ID에 해당하는 회원이 없음
    USER_NOT_FOUND(HttpStatus.NOT_FOUND, "사용자를 찾을 수 없습니다."),

    // ===== 이미지 업로드 =====
    // 400: 파일이 비어 있음
    FILE_EMPTY(HttpStatus.BAD_REQUEST, "업로드할 파일이 없어요."),

    // 413: 5MB 초과
    FILE_TOO_LARGE(HttpStatus.CONTENT_TOO_LARGE, "이미지는 5MB까지 올릴 수 있어요."),

    // 415: 이미지가 아님 (파일 앞부분으로 판별)
    UNSUPPORTED_FILE_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "PNG, JPG, GIF, WebP 이미지만 올릴 수 있어요."),

    // 404: 없는 이미지
    FILE_NOT_FOUND(HttpStatus.NOT_FOUND, "이미지를 찾을 수 없어요."),

    // ===== 기준 데이터 (사업장·장비·점검표) =====
    // 400: 점검표 규칙 위반 (장비 점검표에 장비 종류 없음, 구역 점검표에 반입 주기, 항목 없음)
    INVALID_TEMPLATE(HttpStatus.BAD_REQUEST, "점검표 구성이 올바르지 않아요. 대상·장비 종류·주기·항목을 확인해 주세요."),

    // 404: 회사가 없음
    COMPANY_NOT_FOUND(HttpStatus.NOT_FOUND, "회사를 찾을 수 없어요."),

    // 404: 사업장이 없음
    SITE_NOT_FOUND(HttpStatus.NOT_FOUND, "사업장을 찾을 수 없어요."),

    // 404: 장비 종류가 없음
    EQUIPMENT_TYPE_NOT_FOUND(HttpStatus.NOT_FOUND, "장비 종류를 찾을 수 없어요."),

    // 404: 장비가 없거나, 협력사가 다른 회사 장비를 조회함 (존재 여부를 숨기기 위해 403 대신 404)
    EQUIPMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "장비를 찾을 수 없어요."),

    // 404: 점검표가 없음
    TEMPLATE_NOT_FOUND(HttpStatus.NOT_FOUND, "점검표를 찾을 수 없어요."),

    // 409: 이미 쓰고 있는 관리번호
    DUPLICATE_MANAGE_NO(HttpStatus.CONFLICT, "이미 등록된 관리번호예요."),

    // 409: 같은 이름이 이미 있음 (장비 종류, 같은 사업장의 구역)
    DUPLICATE_NAME(HttpStatus.CONFLICT, "같은 이름이 이미 있어요."),

    // 409: 같은 장비 종류·주기에 사용 중인 점검표가 이미 있음 (QR 점검 때 어느 점검표를 열지 하나로 정해야 함)
    DUPLICATE_ACTIVE_TEMPLATE(HttpStatus.CONFLICT, "같은 장비 종류·주기에 사용 중인 점검표가 이미 있어요. 기존 점검표를 사용 중지한 뒤 만들어 주세요."),

    // 409: 정해진 방향이 아닌 상태 변경 (예: 반출된 장비를 다시 사용 가능으로)
    INVALID_STATUS_CHANGE(HttpStatus.CONFLICT, "지금 상태에서는 바꿀 수 없는 상태예요."),

    // 409: 다른 사람이 먼저 같은 데이터를 바꿈 (낙관적 락 충돌)
    CONCURRENT_UPDATE(HttpStatus.CONFLICT, "다른 사용자가 먼저 변경했어요. 새로고침한 뒤 다시 시도해 주세요."),

    // 400: 점검표 항목에 하나도 빠짐없이, 한 번씩만 답하지 않음
    INVALID_ANSWERS(HttpStatus.BAD_REQUEST, "점검표의 모든 항목에 한 번씩 답해 주세요."),

    // 400: 불량 항목에 사유가 없음
    FAIL_NOTE_REQUIRED(HttpStatus.BAD_REQUEST, "불량 항목에는 사유를 적어 주세요."),

    // 400: 이 장비의 종류에 맞지 않는 점검표 (다른 종류 장비용, 구역용)
    TEMPLATE_MISMATCH(HttpStatus.BAD_REQUEST, "이 대상에 쓸 수 없는 점검표예요."),

    // 400: 없는 사진이거나 다른 사람이 올린 사진
    INVALID_PHOTO(HttpStatus.BAD_REQUEST, "본인이 올린 사진만 붙일 수 있어요."),

    // 404: 이 장비 종류·주기에 사용 중인 점검표가 없음
    NO_ACTIVE_TEMPLATE(HttpStatus.NOT_FOUND, "이 장비 종류·주기에 사용 중인 점검표가 없어요."),

    // 404: 점검 기록이 없거나, 협력사가 다른 회사 장비의 기록을 조회함
    INSPECTION_NOT_FOUND(HttpStatus.NOT_FOUND, "점검 기록을 찾을 수 없어요."),

    // 409: 점검하는 사이에 점검표가 사용 중지됨 (새 점검표로 바뀜)
    TEMPLATE_INACTIVE(HttpStatus.CONFLICT, "점검표가 바뀌었어요. 새로고침한 뒤 다시 점검해 주세요."),

    // 409: 지금 장비 상태에서 할 수 없는 점검 (반입 점검은 반입 대기, 정기 점검은 사용 가능 장비만)
    EQUIPMENT_NOT_INSPECTABLE(HttpStatus.CONFLICT, "지금 장비 상태에서는 이 점검을 할 수 없어요."),

    // 409: 원청 승인 전이거나 반려된 장비 (QR 발급 불가)
    EQUIPMENT_NOT_APPROVED(HttpStatus.CONFLICT, "아직 승인되지 않은 장비예요."),

    // 409: 같은 장비·주기·기간에 이미 점검함
    DUPLICATE_INSPECTION(HttpStatus.CONFLICT, "이 기간에는 이미 점검을 마쳤어요."),

    // 400: 조치완료인데 조치 내용이 없음
    ACTION_NOTE_REQUIRED(HttpStatus.BAD_REQUEST, "어떻게 조치했는지 적어 주세요."),

    // 400: 조치 기한이 없거나 오늘보다 앞임
    INVALID_DUE_DATE(HttpStatus.BAD_REQUEST, "기한은 오늘이나 그 이후 날짜로 정해 주세요."),

    // 400: 반려인데 사유가 없음
    REJECT_REASON_REQUIRED(HttpStatus.BAD_REQUEST, "반려 사유를 적어 주세요."),

    // 404: 조치가 없거나, 협력사가 다른 회사 조치를 조회함
    ACTION_NOT_FOUND(HttpStatus.NOT_FOUND, "조치를 찾을 수 없어요."),

    // 400: 구역이 그 사업장 소속이 아님
    ZONE_NOT_IN_SITE(HttpStatus.BAD_REQUEST, "선택한 사업장의 구역이 아니에요."),

    // 400: 같은 TBM에 같은 참석자(이름+소속)가 두 번
    DUPLICATE_ATTENDEE(HttpStatus.BAD_REQUEST, "이미 참석자로 등록된 사람이에요."),

    // 400: 빈도(1~5)·강도(1~4) 범위를 벗어남
    INVALID_RISK_SCALE(HttpStatus.BAD_REQUEST, "빈도는 1~5, 강도는 1~4 사이로 입력해 주세요."),

    // 400: 위험성 '보통' 이상인데 감소 대책이 없음
    RISK_MEASURE_REQUIRED(HttpStatus.BAD_REQUEST, "위험성이 '보통' 이상인 항목은 감소 대책을 적어 주세요."),

    // 400: 대책 후 빈도·강도가 없거나, 대책 후 점수가 원래보다 낮지 않음
    INVALID_RESIDUAL_RISK(HttpStatus.BAD_REQUEST, "대책 후 빈도·강도를 입력하고, 원래 위험성보다 낮아야 해요."),

    // 404: 구역이 없음
    ZONE_NOT_FOUND(HttpStatus.NOT_FOUND, "구역을 찾을 수 없어요."),

    // 404: 없는 QR이거나, 재발급으로 무효가 된 QR이거나, 협력사가 다른 회사 장비 QR을 찍음
    QR_NOT_FOUND(HttpStatus.NOT_FOUND, "등록되지 않았거나 더 이상 쓰지 않는 QR이에요."),

    // 404: TBM 일지가 없거나, 협력사가 다른 회사 TBM을 조회함
    TBM_NOT_FOUND(HttpStatus.NOT_FOUND, "TBM 일지를 찾을 수 없어요."),

    // 404: 위험성평가가 없음
    RISK_ASSESSMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "위험성평가를 찾을 수 없어요."),

    // 409: 승인된 위험성평가는 고칠 수 없음 (다시 평가하려면 새로 작성)
    RISK_NOT_EDITABLE(HttpStatus.CONFLICT, "승인된 위험성평가는 고칠 수 없어요. 새로 작성해 주세요."),

    // 400: 엑셀 기간이 거꾸로이거나 너무 김 (한 번에 최대 92일)
    INVALID_EXPORT_PERIOD(HttpStatus.BAD_REQUEST, "기간을 확인해 주세요. 시작일이 끝일보다 늦을 수 없고, 한 번에 92일까지 받을 수 있어요."),

    // 409: 구역 점검표는 주기마다 사용 중인 것이 하나만 있어야 함
    DUPLICATE_ACTIVE_ZONE_TEMPLATE(HttpStatus.CONFLICT, "같은 주기에 사용 중인 구역 점검표가 이미 있어요. 기존 점검표를 사용 중지한 뒤 만들어 주세요."),

    // 404: 이 주기에 사용 중인 구역 점검표가 없음
    NO_ACTIVE_ZONE_TEMPLATE(HttpStatus.NOT_FOUND, "이 주기에 사용 중인 구역 점검표가 없어요."),

    // 404: 알림이 없거나 다른 사람의 알림
    NOTIFICATION_NOT_FOUND(HttpStatus.NOT_FOUND, "알림을 찾을 수 없어요."),

    // 409: 작업일이 지난 TBM은 고칠 수 없음
    TBM_LOCKED(HttpStatus.CONFLICT, "작업일이 지난 TBM 일지는 고칠 수 없어요."),

    // 404: 존재하지 않는 API 주소로 요청
    RESOURCE_NOT_FOUND(HttpStatus.NOT_FOUND, "요청한 주소를 찾을 수 없습니다."),

    // 405: 주소는 맞지만 지원하지 않는 HTTP 메서드 (예: GET만 되는 곳에 DELETE)
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "지원하지 않는 요청 방식입니다."),

    // 409: 이미 가입된 이메일로 회원가입 시도
    DUPLICATE_EMAIL(HttpStatus.CONFLICT, "이미 가입된 이메일입니다."),

    // 409: DB 제약 조건 위반 (동시 가입으로 유니크 제약에 걸리는 경우 등)
    DATA_CONFLICT(HttpStatus.CONFLICT, "이미 존재하거나 저장할 수 없는 데이터입니다."),

    // 500: 예상하지 못한 서버 내부 오류 (내부 정보는 숨기고 일반 메시지만 전달)
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "서버 오류가 발생했습니다. 잠시 후 다시 시도해 주세요.");

    // 응답에 사용할 HTTP 상태 코드
    private final HttpStatus status;

    // 사용자에게 보여줄 기본 메시지
    private final String message;

    // enum 상수마다 상태 코드와 메시지를 저장하는 생성자
    ErrorCode(HttpStatus status, String message) {
        // 상태 코드 저장
        this.status = status;
        // 메시지 저장
        this.message = message;
    }

    // HTTP 상태 코드를 꺼내는 메서드
    public HttpStatus getStatus() {
        return status;
    }

    // 기본 메시지를 꺼내는 메서드
    public String getMessage() {
        return message;
    }
}
