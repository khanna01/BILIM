package com.ssafy.bilim.item.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class UpdateItemRequest {

    @NotBlank(message = "물품 이름을 입력해주세요.")
    @Size(max = 200, message = "물품 이름은 200자 이하로 입력해주세요.")
    private String name;

    @Size(max = 100, message = "분류명은 100자 이하로 입력해주세요.")
    private String categoryName;

    @Size(max = 2000, message = "설명은 2000자 이하로 입력해주세요.")
    private String description;

    // 분류명 정규화: 비어 있으면 미분류 (null)
    public void setCategoryName(String categoryName) {
        if (categoryName == null || categoryName.isBlank()) {
            this.categoryName = null;
            return;
        }
        this.categoryName = categoryName.trim();
    }
}
