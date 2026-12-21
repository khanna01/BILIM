package com.ssafy.bilim.item.service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

// 사진 파일을 서버의 업로드 폴더에 저장·조회·삭제 (회원 프로필 사진도 함께 씀)
@Slf4j
@Component
public class ItemImageStorage {

    // 서버가 만드는 파일 이름 형식 (UUID + 확장자)
    private static final Pattern STORAGE_KEY = Pattern.compile("[0-9a-f-]{36}\\.(jpg|png)");

    private final Path root;

    // 상대 경로는 실행 위치에 따라 달라지므로 시작할 때 절대 경로로 고정
    public ItemImageStorage(@Value("${bilim.upload.dir}") String uploadDir) throws IOException {
        this.root = Path.of(uploadDir).toAbsolutePath().normalize();
        Files.createDirectories(root);
    }

    // 파일 이름은 서버가 새로 만들고, 저장한 이름(storage_key)을 돌려줌
    public String save(ItemImageFile file) {
        String storageKey = UUID.randomUUID() + "." + file.type().getExtension();
        try {
            Files.write(resolve(storageKey), file.bytes());
            return storageKey;
        } catch (IOException e) {
            // 디스크가 가득 차는 등으로 쓰다 만 파일 정리
            delete(storageKey);
            throw new UncheckedIOException("사진 파일 저장에 실패했습니다.", e);
        }
    }

    public static boolean isStorageKey(String name) {
        return STORAGE_KEY.matcher(name).matches();
    }

    public Resource load(String storageKey) {
        return new FileSystemResource(resolve(storageKey));
    }

    // 지우지 못해도 DB에 연결되지 않은 파일이 남을 뿐이라, 요청은 실패시키지 않고 기록만 남김
    public void delete(String storageKey) {
        try {
            Files.deleteIfExists(resolve(storageKey));
        } catch (IOException e) {
            log.warn("사진 파일 삭제 실패: {}", storageKey, e);
        }
    }

    // 업로드 폴더 밖을 가리키는 이름은 거절
    private Path resolve(String storageKey) {
        Path path = root.resolve(storageKey).normalize();
        if (!path.startsWith(root)) {
            throw new IllegalArgumentException("업로드 폴더 밖의 경로입니다.");
        }
        return path;
    }
}
