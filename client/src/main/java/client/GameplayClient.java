package client;

import chess.ChessGame;
import client.websocket.ServerMessageObserver;
import model.AuthData;
import websocket.messages.ServerMessage;
import websocket.messages.LoadGameMessage;
import websocket.messages.NotificationMessage;
import websocket.messages.ErrorMessage;
import ui.BoardRenderer;

public class GameplayClient implements ServerMessageObserver {
    private final ServerFacade facade;
    private final AuthData auth;
    private final GameInformation information;
    private ChessGame game;
    private boolean left = false;

    public GameplayClient(ServerFacade facade, AuthData auth, GameInformation information) {
        this.facade = facade;
        this.auth = auth;
        this.information = information;
    }

    public String eval(String input) throws ResponseException {
        Command cmd = Command.parse(input);
        return switch(cmd.name()) {
            case "redraw" -> redraw();
            case "leave" -> leave();
            case "help" -> help();
            default -> "Unknown command. Type help to see available commands.";
        };
    }

    private String redraw() {
        return BoardRenderer.draw(game.getBoard(), information.perspective());
    }

    private String leave() {
        try {
            facade.leave(auth.authToken(), information.gameID());
            return "You have left the game. Type help to see available commands.";
        } catch (ResponseException exception) {
            return "The connection to the server was lost, but you've left the game.";
        } finally {
            left = true;
        }
    }

    public void connect() throws ResponseException {
        facade.connect(auth.authToken(), information.gameID(), this);
    }

    private String help() {
        return """
                redraw - redraw the chess board
                leave - leave the game
                move - make a move in the game
                resign - resign from the game
                highlight - highlight legal moves you can make
                help - show available commands""";
    }

    @Override
    public void notify(ServerMessage message) {
        switch (message.getServerMessageType()) {
            case LOAD_GAME -> {
                LoadGameMessage loadGame = (LoadGameMessage) message;
                game = loadGame.getGame();
                System.out.println();
                System.out.println(BoardRenderer.draw(game.getBoard(), information.perspective()));
            }
            case NOTIFICATION -> {
                NotificationMessage notification = (NotificationMessage) message;
                System.out.println(notification.getMessage());
            }
            case ERROR -> {
                ErrorMessage error = (ErrorMessage) message;
                System.out.println(error.getErrorMessage());
            }
        }
    }

    public boolean hasLeft() {
        return left;
    }
}