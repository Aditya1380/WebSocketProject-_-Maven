package com.aditya;

import org.glassfish.tyrus.server.Server;
//You can remove the unused imports java.io.BufferedReader and java.io.InputStreamReader
import java.io.IOException;

public class WebSocketServer {

	public static void main(String[] args) {
		// Note: The context path is "/"
		Server server = new Server("localhost", 8080, "/", null, ChatEndPoint.class);

		try {
			server.start();
			System.out.println("✅ WebSocket server started at ws://localhost:8080/chat");
			System.out.println("Press ENTER to stop the server...");

			// A simpler, more reliable way to block the main thread:
			// It waits for the first byte of input (which happens when ENTER is pressed)
			System.in.read();

		} catch (IOException e) {
			// Added catch for IOException which System.in.read() throws
			e.printStackTrace();
		} catch (Exception e) {
			e.printStackTrace();
		} finally {
			// This line will only execute AFTER the user provides input (presses ENTER)
			server.stop();
			System.out.println("Server stopped.");
		}
	}
}