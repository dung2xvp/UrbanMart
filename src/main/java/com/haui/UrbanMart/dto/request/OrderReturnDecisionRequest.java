package com.haui.UrbanMart.dto.request;

import jakarta.validation.constraints.Size;

public record OrderReturnDecisionRequest(
        @Size(max = 500) String note
) {
}
