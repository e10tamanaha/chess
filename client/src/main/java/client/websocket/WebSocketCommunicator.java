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
import java.io.IOException;
import java.net.URI;

public class WebSocketCommunicator extends Endpoint {
    private final Session session;
    private final ServerMessageObserver observer;
    private static final Gson GSON = new Gson();

    public WebSocketCommunicator(String serverUrl, ServerMessageObserver observer) throws ResponseException {
        this.observer = observer;
        String wsUrl = serverUrl.replaceFirst("^http", "ws") + "/ws";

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
}