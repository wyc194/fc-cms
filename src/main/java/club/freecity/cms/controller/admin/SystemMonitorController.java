package club.freecity.cms.controller.admin;

import club.freecity.cms.common.Result;
import club.freecity.cms.common.RoleConstants;
import club.freecity.cms.dto.SystemMetricsDto;
import club.freecity.cms.service.SystemMonitorService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/system")
@RequiredArgsConstructor
public class SystemMonitorController {

    private final SystemMonitorService systemMonitorService;

    @GetMapping("/metrics")
    @PreAuthorize(RoleConstants.HAS_ROLE_SUPER_ADMIN)
    public Result<SystemMetricsDto> getMetrics() {
        return Result.success(systemMonitorService.getMetrics());
    }
}
