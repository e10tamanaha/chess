package client;

import chess.ChessGame;

public class GameplayClient implements ServerMessageObserver {
    private final ServerFacade facade;
    private final String authToken;
    private final int gameID;
    private final ChessGame.TeamColor perspective;
    private final boolean isObserver;

    public GameplayClient(ServerFacade facade, String authToken, int gameID, ChessGame.TeamColor perspective, boolean isObserver) {
        this.facade = facade;
        this.authToken = authToken;
        this.gameID = gameID;
        this.perspective = perspective;
        this.isObserver = isObserver;
    }

    public void connect() throws ResponseException {
        facade.connect(authToken, gameID, this);
    }
}