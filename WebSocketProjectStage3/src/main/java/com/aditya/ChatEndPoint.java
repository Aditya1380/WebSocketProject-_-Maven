package com.aditya;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Instant;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.websocket.CloseReason;
import jakarta.websocket.EndpointConfig;
import jakarta.websocket.OnClose;
import jakarta.websocket.OnError;
import jakarta.websocket.OnMessage;
import jakarta.websocket.OnOpen;
import jakarta.websocket.Session;
import jakarta.websocket.server.ServerEndpoint;
import jakarta.websocket.server.ServerEndpointConfig;

@ServerEndpoint(value = "/chat", configurator = ChatEndPoint.AllOriginsConfigurator.class)
public class ChatEndPoint {

    // Thread-safe set of sessions (efficient for concurrent add/remove)
    private static final Set<Session> sessions = ConcurrentHashMap.newKeySet();

    // Shared ObjectMapper for parsing/serializing JSON
    private static final ObjectMapper mapper = new ObjectMapper();

    // Allow all origins (helps when opening HTML file via file:// in dev)
    public static class AllOriginsConfigurator extends ServerEndpointConfig.Configurator {
        @Override
        public boolean checkOrigin(String originHeaderValue) {
            System.out.println("checkOrigin called, origin = " + originHeaderValue);
            return true; // allow for development
        }
    }

    @OnOpen
    public void onOpen(Session session, EndpointConfig config) {
        sessions.add(session);
        System.out.println("ONOPEN session=" + session.getId());
        // Optional: notify everyone that a new (anonymous) participant connected
        sendSystemMessage("A user connected. Users: " + sessions.size());
    }

    @OnMessage
    public void onMessage(String message, Session session) {
        System.out.println("ONMESSAGE from " + session.getId() + " raw: " + message);
        try {
            // Parse incoming JSON: { "username": "...", "message": "..." }
            JsonNode root = mapper.readTree(message);
            String username = root.has("username") ? root.get("username").asText() : "Unknown";
            String text = root.has("message") ? root.get("message").asText() : "";

            // Build outgoing JSON with type and timestamp
            JsonNode out = mapper.createObjectNode()
                    .put("type", "chat")
                    .put("username", username)
                    .put("message", text)
                    .put("ts", Instant.now().toString());

            broadcast(mapper.writeValueAsString(out));
        } catch (Exception e) {
            e.printStackTrace();
            // If parsing fails, send error back to sender
            sendTo(session, buildSystemJson("Invalid message format. Send JSON {username, message}"));
        }
    }

    @OnClose
    public void onClose(Session session, CloseReason reason) {
        sessions.remove(session);
        System.out.println("ONCLOSE session=" + session.getId() + " reason=" + reason);
        sendSystemMessage("A user disconnected. Users: " + sessions.size());
    }

    @OnError
    public void onError(Session session, Throwable throwable) {
        System.out.println("ONERROR session=" + (session != null ? session.getId() : "null"));
        throwable.printStackTrace();
    }

    // Broadcast string (already JSON) to all open sessions (non-blocking)
    private void broadcast(String jsonMessage) {
        for (Session s : sessions) {
            if (s.isOpen()) {
                try {
                    s.getAsyncRemote().sendText(jsonMessage);
                } catch (Exception ex) {
                    ex.printStackTrace();
                }
            }
        }
    }

    // Send message only to one session (non-blocking)
    private void sendTo(Session session, String jsonMessage) {
        if (session != null && session.isOpen()) {
            session.getAsyncRemote().sendText(jsonMessage);
        }
    }

    // Convenience to send system notifications as JSON
    private void sendSystemMessage(String text) {
        sendToAll(buildSystemJson(text));
    }

    private void sendToAll(String jsonMessage) {
        broadcast(jsonMessage);
    }

    private static String buildSystemJson(String text) {
        try {
            JsonNode node = mapper.createObjectNode()
                    .put("type", "system")
                    .put("message", text)
                    .put("ts", Instant.now().toString());
            return mapper.writeValueAsString(node);
        } catch (Exception e) {
            return "{\"type\":\"system\",\"message\":\"" + text + "\"}";
        }
    }
}