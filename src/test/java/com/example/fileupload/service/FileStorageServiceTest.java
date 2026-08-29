package com.example.fileupload.service;

import com.example.fileupload.configuration.FileStorageConfiguration;
import com.example.fileupload.dto.FileUploadResponse;
import com.example.fileupload.exception.FileNotFoundException;
import com.example.fileupload.exception.InvalidFileException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FileStorageServiceTest {

    private FileStorageServiceImpl fileStorageService;
    private FileStorageConfiguration properties;

    @BeforeEach
    void setUp(@TempDir Path tempDir) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        properties = new FileStorageConfiguration();
        properties.setUploadDir(tempDir.toString());
        properties.setMaxSizeBytes(5 * 1024 * 1024); // 5MB
        properties.setAllowedExtensions("jpg,jpeg,png,gif,webp,pdf,docx,xlsx,txt");

        fileStorageService = new FileStorageServiceImpl(properties);
        fileStorageService.init();
    }

    @Test
    @DisplayName("Upload file hợp lệ thành công")
    void storeFile_ValidFile_Success() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "test-image.jpg",
                "image/jpeg",
                "Hello World Image Content".getBytes()
        );

        FileUploadResponse response = fileStorageService.storeFile(file);

        assertNotNull(response);
        assertEquals("test-image.jpg", response.getOriginalFileName());
        assertTrue(response.getFileName().startsWith("test-image_"));
        assertEquals("image/jpeg", response.getFileType());
    }

    @Test
    @DisplayName("Upload file rỗng ném ra InvalidFileException")
    void storeFile_EmptyFile_ThrowsException() {
        MockMultipartFile emptyFile = new MockMultipartFile(
                "file",
                "empty.jpg",
                "image/jpeg",
                new byte[0]
        );

        InvalidFileException exception = assertThrows(InvalidFileException.class, () ->
                fileStorageService.storeFile(emptyFile));

        assertTrue(exception.getMessage().contains("rỗng"));
    }

    @Test
    @DisplayName("Upload file sai định dạng (VD: .exe) ném ra InvalidFileException")
    void storeFile_InvalidExtension_ThrowsException() {
        MockMultipartFile exeFile = new MockMultipartFile(
                "file",
                "malicious.exe",
                "application/x-msdownload",
                "binary data".getBytes()
        );

        InvalidFileException exception = assertThrows(InvalidFileException.class, () ->
                fileStorageService.storeFile(exeFile));

        assertTrue(exception.getMessage().contains("không được phép upload"));
    }

    @Test
    @DisplayName("Upload file vượt quá kích thước cho phép ném ra InvalidFileException")
    void storeFile_ExceedsSize_ThrowsException() {
        byte[] largeData = new byte[6 * 1024 * 1024]; // 6MB (Vượt quá 5MB)
        MockMultipartFile largeFile = new MockMultipartFile(
                "file",
                "large-file.jpg",
                "image/jpeg",
                largeData
        );

        InvalidFileException exception = assertThrows(InvalidFileException.class, () ->
                fileStorageService.storeFile(largeFile));

        assertTrue(exception.getMessage().contains("vượt quá giới hạn"));
    }

    @Test
    @DisplayName("Upload nhiều file thành công")
    void storeMultipleFiles_Success() {
        MockMultipartFile file1 = new MockMultipartFile("files", "doc1.pdf", "application/pdf", "PDF Content 1".getBytes());
        MockMultipartFile file2 = new MockMultipartFile("files", "doc2.txt", "text/plain", "Text Content 2".getBytes());

        List<FileUploadResponse> responses = fileStorageService.storeMultipleFiles(new MockMultipartFile[]{file1, file2});

        assertEquals(2, responses.size());
    }

    @Test
    @DisplayName("Xóa file không tồn tại ném ra FileNotFoundException")
    void deleteFile_NotFound_ThrowsException() {
        assertThrows(FileNotFoundException.class, () ->
                fileStorageService.deleteFile("non-existent-file.jpg"));
    }
}
