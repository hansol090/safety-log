package com.safetylog.excel;

// 내려줄 엑셀 파일: 파일 이름 + 내용
public record ExportFile(String fileName, byte[] content) {
}
