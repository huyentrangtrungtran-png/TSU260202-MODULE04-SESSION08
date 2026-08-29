package com.example.fileupload.service;

import com.example.fileupload.dto.FileUploadResponse;
import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface FileStorageService {
    void init();
    FileUploadResponse storeFile(MultipartFile file);
    List<FileUploadResponse> storeMultipleFiles(MultipartFile[] files);
    Resource loadFileAsResource(String fileName);
    List<FileUploadResponse> loadAllFiles();
    boolean deleteFile(String fileName);
}
