package com.ssafy.bilim.rental.dto;

import jakarta.validation.constraints.Size;

public record CreateReturnRequest(@Size(max = 1000) String memberMessage) {}
