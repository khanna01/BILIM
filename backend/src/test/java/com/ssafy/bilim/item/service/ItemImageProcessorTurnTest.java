package com.ssafy.bilim.item.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.item.TestImages;
import com.ssafy.bilim.item.domain.ItemImageType;
import java.io.IOException;
import java.io.InputStream;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

// 여러 명이 동시에 올릴 때 한 장씩 처리하는지, 오래 기다리면 거절하는지 확인
class ItemImageProcessorTurnTest {

    private final MockMultipartFile photo = new MockMultipartFile("file", TestImages.jpeg());

    @Test
    void photosAreProcessedOneAtATime() throws Exception {
        ItemImageProcessor processor = new ItemImageProcessor();
        AtomicInteger open = new AtomicInteger();
        AtomicInteger maxOpen = new AtomicInteger();
        // 파일을 여는 순간이 몇 장이나 겹치는지 셈
        MockMultipartFile counted = new MockMultipartFile("file", TestImages.jpeg()) {
            @Override
            public InputStream getInputStream() throws IOException {
                maxOpen.accumulateAndGet(open.incrementAndGet(), Math::max);
                try {
                    Thread.sleep(5);
                } catch (InterruptedException e) {
                    throw new IOException(e);
                } finally {
                    open.decrementAndGet();
                }
                return super.getInputStream();
            }
        };

        try (var threads = Executors.newFixedThreadPool(20)) {
            List<Future<ItemImageFile>> results = new ArrayList<>();
            for (int i = 0; i < 20; i++) {
                results.add(threads.submit(() -> processor.process(counted)));
            }
            for (Future<ItemImageFile> result : results) {
                assertEquals(ItemImageType.JPEG, result.get(20, TimeUnit.SECONDS).type());
            }
        }
        assertEquals(1, maxOpen.get());
    }

    @Test
    void waitingTooLongIsRejectedAndNextPhotoWorks() throws Exception {
        ItemImageProcessor processor = new ItemImageProcessor(Duration.ofMillis(100));
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch finish = new CountDownLatch(1);
        // 끝나지 않고 차례를 붙잡고 있는 사진
        MockMultipartFile slow = new MockMultipartFile("file", TestImages.jpeg()) {
            @Override
            public InputStream getInputStream() throws IOException {
                started.countDown();
                try {
                    finish.await(10, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    throw new IOException(e);
                }
                return super.getInputStream();
            }
        };

        try (var threads = Executors.newSingleThreadExecutor()) {
            Future<ItemImageFile> first = threads.submit(() -> processor.process(slow));
            assertTrue(started.await(10, TimeUnit.SECONDS));

            try {
                // 두 번째도 거절돼야 함. 거절된 요청이 남의 차례를 돌려주면 통과해 버림
                assertRejected(ErrorCode.ITEM_IMAGE_BUSY, processor, photo);
                assertRejected(ErrorCode.ITEM_IMAGE_BUSY, processor, photo);
            } finally {
                finish.countDown();
            }
            assertEquals(ItemImageType.JPEG, first.get(10, TimeUnit.SECONDS).type());
        }

        // 실패한 사진 뒤에도 차례가 돌아옴
        MockMultipartFile broken = new MockMultipartFile("file", new byte[]{1, 2, 3});
        assertRejected(ErrorCode.INVALID_ITEM_IMAGE, processor, broken);
        assertEquals(ItemImageType.JPEG, processor.process(photo).type());
    }

    private void assertRejected(ErrorCode code, ItemImageProcessor processor, MockMultipartFile file) {
        BusinessException error = assertThrows(BusinessException.class, () -> processor.process(file));
        assertEquals(code, error.getErrorCode());
    }
}
