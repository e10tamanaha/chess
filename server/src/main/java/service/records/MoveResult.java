package service.records;

import service.GameStatus;

public record MoveResult(GameplayContext context, GameStatus status) {}