package club.freecity.cms.service;

import club.freecity.cms.dto.SystemMetricsDto;

public interface SystemMonitorService {
    SystemMetricsDto getMetrics();
}
