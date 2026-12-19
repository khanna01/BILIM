package com.ssafy.bilim.rental.dto;

import com.ssafy.bilim.item.domain.ItemStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CompleteReturnRequest(@NotNull ItemStatus itemStatus,
                                    @NotBlank @Size(max = 1000) String reason,
                                    @Size(max = 10000) String adminNote) {}
