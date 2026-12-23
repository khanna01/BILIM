package com.ssafy.bilim.item.dto;

import com.ssafy.bilim.item.domain.ItemStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.Locale;

@Getter
@NoArgsConstructor
public class CreateItemRequest {

    @NotBlank(message = "물품 이름을 입력해주세요.")
    @Size(max = 200, message = "물품 이름은 200자 이하로 입력해주세요.")
    private String name;

    @NotNull
    @Pattern(regexp = "ko|en|ja|zh-CN")
    private String sourceLocale = "ko";

    @Size(max = 100, message = "분류명은 100자 이하로 입력해주세요.")
    private String categoryName;

    @Size(max = 2000, message = "설명은 2000자 이하로 입력해주세요.")
    private String description;

    @NotBlank(message = "관리번호를 입력해주세요.")
    @Size(max = 64, message = "관리번호는 64자 이하로 입력해주세요.")
    @Pattern(regexp = "[!-~]*", message = "관리번호에는 영문, 숫자, 특수문자만 사용할 수 있습니다.")
    private String managementCode;

    @NotNull(message = "초기 상태를 선택해주세요.")
    private ItemStatus status;

    // 분류명 정규화: 비어 있으면 미분류(null)
    public void setCategoryName(String categoryName) {
        if (categoryName == null || categoryName.isBlank()) {
            this.categoryName = null;
            return;
        }
        this.categoryName = categoryName.trim();
    }

    // 관리번호 정규화: 앞뒤 공백 제거 후 대문자
    public void setManagementCode(String managementCode) {
        if (managementCode == null) {
            this.managementCode = null;
            return;
        }
        this.managementCode = managementCode.trim().toUpperCase(Locale.ROOT);
    }
}
