package client;

import com.google.gson.Gson;
import java.net.http.HttpClient;

import model.AuthData;
import model.UserData;
import model.GameData;
import chess.ChessGame;
import chess.ChessMove;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;

import client.websocket.WebSocketCommunicator;
import client.websocket.ServerMessageObserver;
import websocket.commands.UserGameCommand;
import websocket.commands.MakeMoveCommand;

public class ServerFacade {
    private static final HttpClient HTTP_CLIENT = HttpClient.newHttpClient();
    private static final Gson GSON = new Gson();
    private record LoginRequest(String username, String password) {}
    private record CreateGameRequest(String gameName) {}
    private record CreateGameResponse(int gameID) {}
    private record JoinGameRequest(ChessGame.TeamColor playerColor, int gameID) {}
    private record ListGamesResponse(List<GameData> games) {}
    private WebSocketCommunicator communicator = null;
    private final String serverUrl;

    public ServerFacade(int port) {
        this.serverUrl = "http://localhost:" + port;
    }

    private static HttpRequest.BodyPublisher bodyPublisher(Object body) {
        return body == null ? BodyPublishers.noBody() : BodyPublishers.ofString(GSON.toJson(body));
    }

    private <T> T makeRequest(String method, String path, Object body, String authToken, 
        Class<T> responseClass, Map<Integer, String> errorMessages) throws ResponseException {
        try {
            var builder = HttpRequest.newBuilder(URI.create(serverUrl + path))
                .method(method, bodyPublisher(body));
            if (authToken != null) {
                builder.header("authorization", authToken);
            }

            HttpResponse<String> response = HTTP_CLIENT.send(builder.build(), BodyHandlers.ofString());

            int status = response.statusCode();
            if (status < 200 || status >= 300) {
                String message = errorMessages.getOrDefault(status, "The server ran into a problem. Please try again");
                throw new ResponseException(message, status);
            }

            return responseClass == null ? null : GSON.fromJson(response.body(), responseClass);
        } catch (IOException | InterruptedException e) {
            throw new ResponseException("Unable to reach the server", e);
        }
    }

    public AuthData register(String username, String password, String email) throws ResponseException {
        var body = new UserData(username, password, email);
        return makeRequest("POST", "/user", body, null, AuthData.class, Map.of(
            400, "Please provide a username, password, and email",
            403, "That username is already taken"));
    }

    public void clear() throws ResponseException {
        makeRequest("DELETE", "/db", null, null, null, Map.of());
    }

    public AuthData login(String username, String password) throws ResponseException {
        var body = new LoginRequest(username, password);
        return makeRequest("POST", "/session", body, null, AuthData.class, Map.of(
            400, "Please provide a username and password",
            401, "Incorrect username or password"));
    }

    public void logout(String authToken) throws ResponseException {
        makeRequest("DELETE", "/session", null, authToken, null, Map.of(
            401, "You are not logged in"));
    }

    public int createGame(String authToken, String gameName) throws ResponseException {
        var body = new CreateGameRequest(gameName);
        CreateGameResponse response = makeRequest("POST", "/game", body, authToken, CreateGameResponse.class, Map.of(
            400, "Please provide a game name",
            401, "You must be logged in to create a game"));
        return response.gameID();
    }

    public List<GameData> listGames(String authToken) throws ResponseException {
        ListGamesResponse response = makeRequest("GET", "/game", null, authToken, ListGamesResponse.class, Map.of(
            401, "You must be logged in to list games"));
        return response.games();
    }

    public void joinGame(String authToken, int gameID, ChessGame.TeamColor playerColor) throws ResponseException {
        var body = new JoinGameRequest(playerColor, gameID);
        makeRequest("PUT", "/game", body, authToken, null, Map.of(
            400, "That game doesn't exist",
            401, "You must be logged in to join a game",
            403, "That color is already taken in this game"));
    }

    public void connect(String authToken, int gameID, ServerMessageObserver observer) throws ResponseException {
        if (communicator != null) {
            communicator.close();
        }

        communicator = new WebSocketCommunicator(serverUrl, observer);
        UserGameCommand connect = new UserGameCommand(UserGameCommand.CommandType.CONNECT, authToken, gameID);
        communicator.send(connect);
    }

    private void checkAndSend(UserGameCommand command) throws ResponseException {
        if (communicator == null) {
            throw new ResponseException("Error: connection is closed", 0);
        }

        communicator.send(command);
    }

    public void makeMove(String authToken, int gameID, ChessMove move) throws ResponseException {
        MakeMoveCommand makeMove = new MakeMoveCommand(authToken, gameID, move);
        checkAndSend(makeMove);
    }

    public void resign(String authToken, int gameID) throws ResponseException {
        UserGameCommand resign = new UserGameCommand(UserGameCommand.CommandType.RESIGN, authToken, gameID);
        checkAndSend(resign);
    }

    public void leave(String authToken, int gameID) throws ResponseException {
        UserGameCommand leave = new UserGameCommand(UserGameCommand.CommandType.LEAVE, authToken, gameID);
        checkAndSend(leave);
        communicator.close();
        communicator = null;
    }
}