package client.websocket;

import com.google.gson.Gson;
import client.ResponseException;
import jakarta.websocket.Session;
import jakarta.websocket.ContainerProvider;
import jakarta.websocket.DeploymentException;
import jakarta.websocket.Endpoint;
import jakarta.websocket.EndpointConfig;
import jakarta.websocket.WebSocketContainer;
import jakarta.websocket.MessageHandler;
import jakarta.websocket.RemoteEndpoint;
import java.io.IOException;
import java.net.URI;
import websocket.messages.ServerMessage;
import websocket.messages.LoadGameMessage;
import websocket.messages.NotificationMessage;
import websocket.messages.ErrorMessage;
import websocket.commands.UserGameCommand;

public class WebSocketCommunicator extends Endpoint {
    private final Session session;
    private final ServerMessageObserver observer;
    private static final Gson GSON = new Gson();

    public WebSocketCommunicator(String url, ServerMessageObserver observer) throws ResponseException {
        this.observer = observer;
        String wsUrl = url.replaceFirst("^http", "ws") + "/ws";

        try {
            URI uri = URI.create(wsUrl);
            WebSocketContainer container = ContainerProvider.getWebSocketContainer();
            session = container.connectToServer(this, uri);
        } catch (DeploymentException | IOException | IllegalArgumentException e) {
            throw new ResponseException("Error: unable to connect to server", e);
        }

        session.addMessageHandler(new MessageHandler.Whole<String>() {
            @Override
            public void onMessage(String message) {
                handleMessage(message);
            }
        });
    }

    @Override
    public void onOpen(Session session, EndpointConfig endpointConfig) {}

    @Override
    public void onError(Session session, Throwable throwable) {
        System.err.println("" + throwable);
    }

    private void handleMessage(String json) {
        ServerMessage message = GSON.fromJson(json, ServerMessage.class);

        if (message == null || message.getServerMessageType() == null) {
            throw new IllegalArgumentException("Error: message is either null or its server message type is null");
        }

        ServerMessage result = switch (message.getServerMessageType()) {
            case LOAD_GAME -> GSON.fromJson(json, LoadGameMessage.class);
            case ERROR -> GSON.fromJson(json, ErrorMessage.class);
            case NOTIFICATION -> GSON.fromJson(json, NotificationMessage.class);
        };
        
        observer.notify(result);
    }

    public void send(UserGameCommand command) throws ResponseException {
        if (session == null || !session.isOpen()) {
            throw new ResponseException("Error: connection is closed", 0);
        }
        String json = GSON.toJson(command);
        RemoteEndpoint.Basic connection = session.getBasicRemote();
        try {
            connection.sendText(json);
        } catch (IOException exception) {
            throw new ResponseException("Error: unable to send command", exception);
        }
    }

    public void close() throws ResponseException {
        try {
            session.close();
        } catch (IOException exception) {
            throw new ResponseException("Error: unable to close the connection", exception);
        }
    }
}