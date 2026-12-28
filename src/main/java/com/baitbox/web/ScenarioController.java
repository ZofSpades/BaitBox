package com.baitbox.web;

import com.baitbox.dto.ScenarioResponse;
import com.baitbox.repo.ScenarioRepository;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/scenarios")
public class ScenarioController {

    private final ScenarioRepository scenarioRepository;

    public ScenarioController(ScenarioRepository scenarioRepository) {
        this.scenarioRepository = scenarioRepository;
    }

    @GetMapping
    public List<ScenarioResponse> list() {
        return scenarioRepository.findAll(Sort.by("id")).stream()
                .map(ScenarioResponse::from)
                .toList();
    }
}
