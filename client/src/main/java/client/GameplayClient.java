package client;

import chess.*;
import client.websocket.ServerMessageObserver;
import model.AuthData;
import websocket.messages.ServerMessage;
import websocket.messages.LoadGameMessage;
import websocket.messages.NotificationMessage;
import websocket.messages.ErrorMessage;
import ui.BoardRenderer;

import java.util.Collection;
import java.util.HashSet;
import java.util.Scanner;
import java.util.Set;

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
            case "move" -> move(cmd.params());
            case "resign" -> resign();
            case "highlight" -> highlight(cmd.params());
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

    private String move(String[] params) {
        try {
            ChessMove move = parseMove(params);
            facade.makeMove(auth.authToken(), information.gameID(), move);
            return "";
        } catch (ResponseException exception) {
            return exception.getMessage();
        }
    }

    private ChessMove parseMove(String[] params) throws ResponseException {
        if (params.length != 2 && params.length != 3) {
            throw new ResponseException("Type in: move <FROM> <TO> [q|r|b|n]", 0);
        }

        ChessPosition start;
        ChessPosition end;

        try {
            start = ChessNotation.parsePosition(params[0]);
            end = ChessNotation.parsePosition(params[1]);
        } catch (IllegalArgumentException exception) {
            throw new ResponseException("Squares have to be a letter a-h and a number 1-8", 0);
        }

        ChessPiece.PieceType promotion = params.length == 3 ? parsePromotion(params[2]) : null;
        return new ChessMove(start, end, promotion);
    }

    private ChessPiece.PieceType parsePromotion(String letter) throws ResponseException {
        return switch (letter.toLowerCase()) {
            case "q" -> ChessPiece.PieceType.QUEEN;
            case "r" -> ChessPiece.PieceType.ROOK;
            case "b" -> ChessPiece.PieceType.BISHOP;
            case "n" -> ChessPiece.PieceType.KNIGHT;
            default -> throw new ResponseException("Promotion piece has to be q, r, b, or n", 0);
        };
    }

    private String resign() {
        System.out.println("Do you really want to resign? (type yes/no)");
        Scanner scanner = new Scanner(System.in);
        String response = scanner.nextLine();

        while (!response.equalsIgnoreCase("yes") && !response.equalsIgnoreCase("no")) {
            System.out.println("Type either yes or no.");
            response = scanner.nextLine();
        }

        if (response.equalsIgnoreCase("yes")) {
            try {
                facade.resign(auth.authToken(), information.gameID());
                return "";
            } catch (ResponseException exception) {
                return exception.getMessage();
            }
        } else {
            return "You have not resigned.";
        }
    }

    private String highlight(String[] params) {
        if (params.length != 1) {
            return "Enter highlight <SQUARE>.";
        }

        ChessPosition start;

        try {
            start = ChessNotation.parsePosition(params[0]);
        } catch (IllegalArgumentException exception) {
            return exception.getMessage();
        }

        Collection<ChessMove> moves = game.validMoves(start);
        
        if (moves == null) {
            return "Cannot highlight empty square";
        }

        Set<ChessPosition> targetSquares = new HashSet<>();

        for (ChessMove move : moves) {
            targetSquares.add(move.getEndPosition());
        }

        return BoardRenderer.draw(game.getBoard(), information.perspective(), start, targetSquares);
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