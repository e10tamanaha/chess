package service.records;

import model.GameData;
import service.PlayerRole;

public record GameplayContext(String username, GameData gameData, PlayerRole role) {}