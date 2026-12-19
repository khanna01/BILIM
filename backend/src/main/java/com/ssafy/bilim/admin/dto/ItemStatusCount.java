package com.ssafy.bilim.admin.dto;

import com.ssafy.bilim.item.domain.ItemStatus;

public record ItemStatusCount(ItemStatus status, long count) {}
