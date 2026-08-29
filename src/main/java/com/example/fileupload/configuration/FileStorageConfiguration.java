package com.example.fileupload.configuration;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "file")
public class FileStorageConfiguration {

    // Mặc định: F:/rikkei/tsubasa/images
    private String uploadDir = "F:/rikkei/tsubasa/images";

    // Mặc định 5MB (5 * 1024 * 1024 = 5,242,880 bytes)
    private long maxSizeBytes = 5 * 1024 * 1024;

    // Chuỗi đuôi mở rộng file cho phép, phân tách bằng dấu phẩy.
    private String allowedExtensions = "jpg,jpeg,png,gif,webp,pdf,docx,xlsx,txt";

    // Lấy danh sách đuôi file được phép (viết thường)
    public List<String> getAllowedExtensionList() {
        return Arrays.stream(allowedExtensions.split(","))
                .map(String::trim)
                .map(String::toLowerCase)
                .toList();
    }
}
