package com.baitbox.web;

import com.baitbox.dto.RunRequest;
import com.baitbox.dto.RunSummary;
import com.baitbox.dto.TraceResponse;
import com.baitbox.run.RunService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/runs")
public class RunController {

    private final RunService runService;

    public RunController(RunService runService) {
        this.runService = runService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RunSummary start(@Valid @RequestBody RunRequest request) {
        return runService.startRun(request);
    }

    @GetMapping("/{id}")
    public RunSummary get(@PathVariable String id) {
        return runService.getRun(id);
    }

    @GetMapping("/{id}/trace")
    public TraceResponse trace(@PathVariable String id) {
        return runService.getTrace(id);
    }
}
