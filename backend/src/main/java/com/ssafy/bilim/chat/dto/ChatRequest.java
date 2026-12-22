package com.ssafy.bilim.chat.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;

public record ChatRequest(
        @NotBlank(message = "질문을 입력해 주세요.")
        @Size(max = 300, message = "질문은 300자 이하로 입력해 주세요.")
        String message,
        @Size(max = 300) String previousQuestion,
        @Size(max = 3) List<@NotNull @Positive Long> previousItemIds,
        @Size(max = 4) List<@Valid @NotNull Turn> history,
        @Size(max = 5) String locale
) {
    public record Turn(@NotBlank @Size(max = 300) String question,
                       @NotNull @Size(max = 3) List<@NotNull @Positive Long> itemIds) {
    }
}
