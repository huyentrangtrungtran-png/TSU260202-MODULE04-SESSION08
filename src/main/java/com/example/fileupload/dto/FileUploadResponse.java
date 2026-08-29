package com.example.fileupload.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FileUploadResponse {

    private String fileName;
    private String originalFileName;
    private String fileDownloadUri;
    private String fileType;
    private long size; // Dung lượng tính bằng Bytes
    private String formattedSize; // Chuỗi hiển thị dung lượng dễ đọc (VD: 2.5 MB)
    private LocalDateTime uploadTime;
}
