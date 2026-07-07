package com.bikeassembly.controller.report;

import com.bikeassembly.result.Result;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 积木报表（JimuReport）集成控制器。
 * 返回积木报表前端页面 URL。
 */
@Slf4j
@RestController
@RequestMapping("/admin/report/jimu")
@RequiredArgsConstructor
public class JMReportController {

    @Value("${bike.report.jimu-url:}")
    private String jimuUrl;

    @GetMapping("/url")
    public Result<String> getJMReportUrl(HttpServletRequest request) {
        String scheme = request.getScheme();
        String serverName = request.getServerName();
        int serverPort = request.getServerPort();

        String reportUrl;
        if (jimuUrl != null && !jimuUrl.isBlank()) {
            reportUrl = jimuUrl + "/jmreport/list";
        } else {
            reportUrl = scheme + "://" + serverName + ":" + serverPort + "/jmreport/list";
        }
        log.info("积木报表地址: {}", reportUrl);
        return Result.success(reportUrl);
    }
}
