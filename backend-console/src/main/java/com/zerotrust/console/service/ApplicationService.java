package com.zerotrust.console.service;

import com.zerotrust.console.entity.Application;
import com.zerotrust.console.repository.ApplicationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ApplicationService {

    private final ApplicationRepository applicationRepository;

    public List<Application> findAll() {
        return applicationRepository.findAll();
    }

    public Application findById(Long id) {
        return applicationRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Application not found"));
    }

    public Application save(Application app) {
        return applicationRepository.save(app);
    }

    public void updateStatus(Long id, boolean enabled) {
        Application app = findById(id);
        app.setEnabled(enabled);
        applicationRepository.save(app);
    }

    public void delete(Long id) {
        applicationRepository.deleteById(id);
    }
}
