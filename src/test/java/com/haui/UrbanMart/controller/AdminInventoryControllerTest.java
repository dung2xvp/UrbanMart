package com.haui.UrbanMart.controller;

import com.haui.UrbanMart.exception.BadRequestException;
import com.haui.UrbanMart.service.AdminInventoryAdjustmentService;
import com.haui.UrbanMart.service.BranchInventoryService;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;

import java.lang.reflect.Method;
import java.time.OffsetDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

class AdminInventoryControllerTest {

    @Test
    void rejectsInvalidPaginationBeforeCallingService() {
        BranchInventoryService branchInventoryService = mock(BranchInventoryService.class);
        AdminInventoryAdjustmentService adjustmentService =
                mock(AdminInventoryAdjustmentService.class);
        AdminInventoryController controller = new AdminInventoryController(
                branchInventoryService,
                adjustmentService
        );

        assertThrows(
                BadRequestException.class,
                () -> controller.getInventoryDecreases(
                        null,
                        null,
                        null,
                        null,
                        null,
                        0,
                        101
                )
        );

        verifyNoInteractions(adjustmentService);
    }

    @Test
    void limitsEndpointToAdmins() throws NoSuchMethodException {
        Method endpoint = AdminInventoryController.class.getMethod(
                "getInventoryDecreases",
                UUID.class,
                UUID.class,
                String.class,
                OffsetDateTime.class,
                OffsetDateTime.class,
                int.class,
                int.class
        );

        assertEquals(
                "hasRole('ADMIN')",
                endpoint.getAnnotation(PreAuthorize.class).value()
        );
    }
}
