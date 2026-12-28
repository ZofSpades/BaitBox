package com.baitbox.web;

import com.baitbox.dto.LeaderboardResponse;
import com.baitbox.run.RunService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/leaderboard")
public class LeaderboardController {

    private final RunService runService;

    public LeaderboardController(RunService runService) {
        this.runService = runService;
    }

    @GetMapping
    public LeaderboardResponse leaderboard() {
        return new LeaderboardResponse(runService.leaderboard());
    }
}
