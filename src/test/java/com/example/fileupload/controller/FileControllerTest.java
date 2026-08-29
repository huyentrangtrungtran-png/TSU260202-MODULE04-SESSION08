package com.example.fileupload.controller;

import com.example.fileupload.dto.FileUploadResponse;
import com.example.fileupload.exception.handler.GlobalExceptionHandler;
import com.example.fileupload.exception.InvalidFileException;
import com.example.fileupload.service.FileStorageService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(FileController.class)
@Import(GlobalExceptionHandler.class)
class FileControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private FileStorageService fileStorageService;

    @Test
    @DisplayName("API Upload File thành công trả về HTTP 200")
    void uploadFile_Success() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "sample.jpg",
                "image/jpeg",
                "sample data".getBytes()
        );

        FileUploadResponse response = FileUploadResponse.builder()
                .fileName("sample_1234.jpg")
                .originalFileName("sample.jpg")
                .fileDownloadUri("http://localhost:8080/api/files/download/sample_1234.jpg")
                .fileType("image/jpeg")
                .size(11L)
                .formattedSize("11 B")
                .uploadTime(LocalDateTime.now())
                .build();

        when(fileStorageService.storeFile(any())).thenReturn(response);

        mockMvc.perform(multipart("/api/files/upload").file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Upload file thành công!"))
                .andExpect(jsonPath("$.data.fileName").value("sample_1234.jpg"));
    }

    @Test
    @DisplayName("API Upload File không hợp lệ bị bắt bởi @RestControllerAdvice trả về HTTP 400 Bad Request")
    void uploadFile_InvalidFile_ReturnsBadRequest() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "virus.exe",
                "application/octet-stream",
                "bad data".getBytes()
        );

        when(fileStorageService.storeFile(any()))
                .thenThrow(new InvalidFileException("Định dạng file '.exe' không được phép upload!"));

        mockMvc.perform(multipart("/api/files/upload").file(file))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value("Định dạng file '.exe' không được phép upload!"));
    }
}
