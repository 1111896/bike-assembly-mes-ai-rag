package com.bikeassembly.controller.admin;

import com.bikeassembly.annotation.RequirePermission;
import com.bikeassembly.constant.PermissionConstant;
import com.bikeassembly.result.Result;
import com.bikeassembly.vo.AiModelStatusVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Readiness alias for dashboards and deployment checks. */
@RestController
@RequestMapping("/admin/ai")
@RequiredArgsConstructor
public class AiReadinessController {
    private final AiModelController modelController;

    @RequirePermission(PermissionConstant.ADMIN_AI_VIEW)
    @GetMapping("/readiness")
    public Result<AiModelStatusVO> readiness() {
        return modelController.status();
    }
}
