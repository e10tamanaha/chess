package service.records;

import java.util.Collection;
import model.GameData;

public record ListGamesResult(Collection<GameData> games) {}