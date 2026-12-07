package com.campussphere.service;

import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

public interface FileStorageService {

    String storeImage(MultipartFile file, String subDirectory);

    Resource loadAsResource(String relativePath);

    void deleteIfExists(String relativePath);
}
