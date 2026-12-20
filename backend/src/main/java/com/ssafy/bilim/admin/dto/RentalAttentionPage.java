package com.ssafy.bilim.admin.dto;

import java.time.LocalDateTime;
import java.util.List;

public record RentalAttentionPage(LocalDateTime snapshotAt, List<RentalAttentionItem> items,
                                  int page, int size, long total) {}
