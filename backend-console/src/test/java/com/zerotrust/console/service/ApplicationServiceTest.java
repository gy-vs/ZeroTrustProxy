package com.zerotrust.console.service;

import com.zerotrust.console.entity.Application;
import com.zerotrust.console.repository.ApplicationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ApplicationServiceTest {

    @Mock
    private ApplicationRepository applicationRepository;

    @InjectMocks
    private ApplicationService applicationService;

    @Test
    void testSave_Success() {
        Application app = new Application();
        app.setName("test-app");
        app.setUpstream("http://localhost:8082");
        app.setPathPrefix("/test");

        when(applicationRepository.save(any(Application.class))).thenAnswer(i -> {
            Application a = i.getArgument(0);
            a.setId(1L);
            return a;
        });

        Application result = applicationService.save(app);

        assertNotNull(result);
        assertEquals("test-app", result.getName());
        verify(applicationRepository).save(any(Application.class));
    }

    @Test
    void testFindAll() {
        List<Application> apps = Arrays.asList(
            createApp(1L, "app1"),
            createApp(2L, "app2")
        );

        when(applicationRepository.findAll()).thenReturn(apps);

        List<Application> result = applicationService.findAll();

        assertEquals(2, result.size());
    }

    @Test
    void testFindById_Found() {
        Application app = createApp(1L, "test-app");

        when(applicationRepository.findById(1L)).thenReturn(Optional.of(app));

        Application result = applicationService.findById(1L);

        assertEquals("test-app", result.getName());
    }

    @Test
    void testFindById_NotFound() {
        when(applicationRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class, () -> applicationService.findById(999L));
    }

    @Test
    void testUpdateStatus_Enable() {
        Application app = createApp(1L, "test-app");
        app.setEnabled(false);

        when(applicationRepository.findById(1L)).thenReturn(Optional.of(app));
        when(applicationRepository.save(any(Application.class))).thenAnswer(i -> i.getArgument(0));

        applicationService.updateStatus(1L, true);

        assertTrue(app.isEnabled());
        verify(applicationRepository).save(app);
    }

    @Test
    void testUpdateStatus_Disable() {
        Application app = createApp(1L, "test-app");
        app.setEnabled(true);

        when(applicationRepository.findById(1L)).thenReturn(Optional.of(app));
        when(applicationRepository.save(any(Application.class))).thenAnswer(i -> i.getArgument(0));

        applicationService.updateStatus(1L, false);

        assertFalse(app.isEnabled());
        verify(applicationRepository).save(app);
    }

    @Test
    void testDelete() {
        doNothing().when(applicationRepository).deleteById(1L);

        applicationService.delete(1L);

        verify(applicationRepository).deleteById(1L);
    }

    private Application createApp(Long id, String name) {
        Application app = new Application();
        app.setId(id);
        app.setName(name);
        app.setEnabled(true);
        return app;
    }
}
