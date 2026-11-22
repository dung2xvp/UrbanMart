package com.haui.UrbanMart.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record StockRequestApprovalRequest(
        @Size(max = 500, message = "Ghi chú không được vượt quá 500 ký tự")
        String note,

        @NotEmpty(message = "Phải có số lượng duyệt cho các sản phẩm")
        @Size(max = 100, message = "Mỗi quyết định tối đa 100 sản phẩm")
        List<@NotNull @Valid StockRequestApprovalItemRequest> items
) {
}
