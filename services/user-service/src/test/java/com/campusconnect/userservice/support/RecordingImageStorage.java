package com.campusconnect.userservice.support;

import com.campusconnect.userservice.media.ImageStorage;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** A fake image store: remembers what would have been deleted, and never calls Cloudinary. */
public class RecordingImageStorage implements ImageStorage {

    private final List<String> deleted = new CopyOnWriteArrayList<>();

    @Override
    public void delete(String publicId) {
        deleted.add(publicId);
    }

    public List<String> deleted() {
        return List.copyOf(deleted);
    }

    public void clear() {
        deleted.clear();
    }

    @TestConfiguration(proxyBeanMethods = false)
    public static class Config {

        @Bean
        @Primary
        RecordingImageStorage recordingImageStorage() {
            return new RecordingImageStorage();
        }
    }
}
