package com.example.fileupload.service;

import com.example.fileupload.configuration.FileStorageConfiguration;
import com.example.fileupload.dto.FileUploadResponse;
import com.example.fileupload.exception.FileNotFoundException;
import com.example.fileupload.exception.FileStorageException;
import com.example.fileupload.exception.InvalidFileException;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Stream;

@Slf4j
@Service
public class FileStorageServiceImpl implements FileStorageService {

    private final Path fileStorageLocation;
    private final FileStorageConfiguration fileStorageConfiguration;

    public FileStorageServiceImpl(FileStorageConfiguration fileStorageConfiguration) {
        this.fileStorageConfiguration = fileStorageConfiguration;
        this.fileStorageLocation = Paths.get(fileStorageConfiguration.getUploadDir())
                .toAbsolutePath().normalize();
    }

    @Override
    @PostConstruct
    public void init() {
        try {
            Files.createDirectories(this.fileStorageLocation);
            log.info("Khởi tạo thư mục lưu trữ file tại: {}", this.fileStorageLocation);
        } catch (Exception ex) {
            throw new FileStorageException("Không thể tạo thư mục lưu trữ file tại " + this.fileStorageLocation, ex);
        }
    }

    @Override
    public FileUploadResponse storeFile(MultipartFile file) {
        // 1. Kiểm tra file rỗng
        if (file == null || file.isEmpty()) {
            throw new InvalidFileException("File upload không được để rỗng!");
        }

        // 2. Validate dung lượng file
        if (file.getSize() > fileStorageConfiguration.getMaxSizeBytes()) {
            throw new InvalidFileException(String.format(
                    "Kích thước file '%s' (%s) vượt quá giới hạn tối đa cho phép (%s)!",
                    file.getOriginalFilename(),
                    formatBytes(file.getSize()),
                    formatBytes(fileStorageConfiguration.getMaxSizeBytes())
            ));
        }

        // 3. Làm sạch tên file & kiểm tra Path Traversal
        String originalFileName = StringUtils.cleanPath(Objects.requireNonNull(file.getOriginalFilename()));
        if (originalFileName.contains("..")) {
            throw new InvalidFileException("Tên file chứa ký tự đường dẫn không hợp lệ: " + originalFileName);
        }

        // 4. Validate định dạng file (Extension)
        String fileExtension = getFileExtension(originalFileName);
        List<String> allowedExts = fileStorageConfiguration.getAllowedExtensionList();
        if (fileExtension.isEmpty() || !allowedExts.contains(fileExtension.toLowerCase())) {
            throw new InvalidFileException(String.format(
                    "Định dạng file '.%s' không được phép upload! Các định dạng được hỗ trợ: %s",
                    fileExtension,
                    fileStorageConfiguration.getAllowedExtensions()
            ));
        }

        try {
            // 5. Sinh tên file duy nhất để tránh trùng lặp
            String baseName = getBaseName(originalFileName);
            String storedFileName = baseName + "_" + UUID.randomUUID().toString().substring(0, 8) + "." + fileExtension;
            Path targetLocation = this.fileStorageLocation.resolve(storedFileName);

            // 6. Ghi file vào thư mục F:\rikkei\tsubasa\images
            Files.copy(file.getInputStream(), targetLocation, StandardCopyOption.REPLACE_EXISTING);
            log.info("Đã lưu file thành công: {} -> {}", originalFileName, targetLocation);

            // 7. Tạo URI download
            String fileDownloadUri = ServletUriComponentsBuilder.fromCurrentContextPath()
                    .path("/api/files/download/")
                    .path(storedFileName)
                    .toUriString();

            return FileUploadResponse.builder()
                    .fileName(storedFileName)
                    .originalFileName(originalFileName)
                    .fileDownloadUri(fileDownloadUri)
                    .fileType(file.getContentType())
                    .size(file.getSize())
                    .formattedSize(formatBytes(file.getSize()))
                    .uploadTime(LocalDateTime.now())
                    .build();

        } catch (IOException ex) {
            throw new FileStorageException("Không thể lưu trữ file " + originalFileName + ". Vui lòng thử lại!", ex);
        }
    }

    @Override
    public List<FileUploadResponse> storeMultipleFiles(MultipartFile[] files) {
        if (files == null || files.length == 0) {
            throw new InvalidFileException("Vui lòng chọn ít nhất 1 file để upload!");
        }

        List<FileUploadResponse> responseList = new ArrayList<>();
        for (MultipartFile file : files) {
            if (file != null && !file.isEmpty()) {
                FileUploadResponse response = storeFile(file);
                responseList.add(response);
            }
        }

        if (responseList.isEmpty()) {
            throw new InvalidFileException("Tất cả các file tải lên đều rỗng hoặc không hợp lệ!");
        }

        return responseList;
    }

    @Override
    public Resource loadFileAsResource(String fileName) {
        try {
            Path filePath = this.fileStorageLocation.resolve(fileName).normalize();
            if (!filePath.startsWith(this.fileStorageLocation)) {
                throw new InvalidFileException("Yêu cầu tải file ngoài thư mục cho phép!");
            }

            Resource resource = new UrlResource(filePath.toUri());
            if (resource.exists() && resource.isReadable()) {
                return resource;
            } else {
                throw new FileNotFoundException("Không tìm thấy file hoặc không thể đọc file: " + fileName);
            }
        } catch (MalformedURLException ex) {
            throw new FileNotFoundException("Đường dẫn file không hợp lệ: " + fileName, ex);
        }
    }

    @Override
    public List<FileUploadResponse> loadAllFiles() {
        try (Stream<Path> stream = Files.walk(this.fileStorageLocation, 1)) {
            return stream
                    .filter(path -> !path.equals(this.fileStorageLocation) && Files.isRegularFile(path))
                    .map(this::buildFileUploadResponseFromPath)
                    .toList();
        } catch (IOException ex) {
            throw new FileStorageException("Không thể đọc danh sách file từ thư mục lưu trữ!", ex);
        }
    }

    @Override
    public boolean deleteFile(String fileName) {
        try {
            Path filePath = this.fileStorageLocation.resolve(fileName).normalize();
            if (!filePath.startsWith(this.fileStorageLocation)) {
                throw new InvalidFileException("Yêu cầu xóa file ngoài thư mục cho phép!");
            }

            boolean deleted = Files.deleteIfExists(filePath);
            if (!deleted) {
                throw new FileNotFoundException("Không tìm thấy file để xóa: " + fileName);
            }
            log.info("Đã xóa file thành công: {}", fileName);
            return true;
        } catch (IOException ex) {
            throw new FileStorageException("Lỗi khi xóa file: " + fileName, ex);
        }
    }

    private FileUploadResponse buildFileUploadResponseFromPath(Path path) {
        try {
            String fileName = path.getFileName().toString();
            long size = Files.size(path);
            BasicFileAttributes attrs = Files.readAttributes(path, BasicFileAttributes.class);
            LocalDateTime uploadTime = LocalDateTime.ofInstant(attrs.creationTime().toInstant(), ZoneId.systemDefault());

            String contentType;
            try {
                contentType = Files.probeContentType(path);
            } catch (IOException e) {
                contentType = "application/octet-stream";
            }
            if (contentType == null) {
                contentType = "application/octet-stream";
            }

            String fileDownloadUri = ServletUriComponentsBuilder.fromCurrentContextPath()
                    .path("/api/files/download/")
                    .path(fileName)
                    .toUriString();

            return FileUploadResponse.builder()
                    .fileName(fileName)
                    .originalFileName(extractOriginalName(fileName))
                    .fileDownloadUri(fileDownloadUri)
                    .fileType(contentType)
                    .size(size)
                    .formattedSize(formatBytes(size))
                    .uploadTime(uploadTime)
                    .build();
        } catch (IOException ex) {
            throw new FileStorageException("Lỗi đọc thuộc tính file: " + path.getFileName(), ex);
        }
    }

    private String getFileExtension(String fileName) {
        if (fileName == null || !fileName.contains(".")) {
            return "";
        }
        return fileName.substring(fileName.lastIndexOf(".") + 1);
    }

    private String getBaseName(String fileName) {
        if (fileName == null) return "";
        int dotIndex = fileName.lastIndexOf(".");
        return (dotIndex == -1) ? fileName : fileName.substring(0, dotIndex);
    }

    private String extractOriginalName(String storedFileName) {
        int lastUnderscore = storedFileName.lastIndexOf("_");
        int lastDot = storedFileName.lastIndexOf(".");
        if (lastUnderscore != -1 && lastDot != -1 && lastUnderscore < lastDot) {
            return storedFileName.substring(0, lastUnderscore) + storedFileName.substring(lastDot);
        }
        return storedFileName;
    }

    private String formatBytes(long bytes) {
        if (bytes < 1024) return bytes + " B";
        int exp = (int) (Math.log(bytes) / Math.log(1024));
        char pre = "KMGTPE".charAt(exp - 1);
        return String.format("%.2f %sB", bytes / Math.pow(1024, exp), pre);
    }
}
