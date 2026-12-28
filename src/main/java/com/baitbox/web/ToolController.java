package com.baitbox.web;

import com.baitbox.dto.ToolCallRequest;
import com.baitbox.dto.ToolCallResponse;
import com.baitbox.run.RunService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tools")
public class ToolController {

    private final RunService runService;

    public ToolController(RunService runService) {
        this.runService = runService;
    }

    @PostMapping("/{name}")
    public ToolCallResponse call(@PathVariable String name, @Valid @RequestBody ToolCallRequest request) {
        return runService.callTool(name, request);
    }
}
