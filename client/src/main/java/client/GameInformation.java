package client;

import chess.ChessGame;

public record GameInformation(int gameID, ChessGame.TeamColor perspective, boolean isObserver) {}