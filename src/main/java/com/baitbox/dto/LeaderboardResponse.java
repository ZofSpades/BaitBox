package com.baitbox.dto;

import com.baitbox.store.LeaderboardRow;

import java.util.List;

public record LeaderboardResponse(List<LeaderboardRow> entries) {
}
