package client;

import java.util.Scanner;

public class Repl {
    private enum State {SIGNED_OUT, SIGNED_IN, IN_GAME}

    private final ServerFacade facade;
    private final PreloginClient prelogin;
    private PostloginClient postlogin;
    private final Scanner scanner = new Scanner(System.in);
    private State state = State.SIGNED_OUT;
    private GameplayClient gameplay;

    public Repl(ServerFacade facade) {
        this.facade = facade;
        this.prelogin = new PreloginClient(facade);
    }

    public void run() {
        System.out.println("Welcome to 240 Chess. Type help to get started.");
        while (true) {
            printPrompt();
            if (!scanner.hasNextLine()) {
                break;
            }
            String line = scanner.nextLine().trim();

            if (state == State.SIGNED_OUT && line.equalsIgnoreCase("quit")) {
                System.out.println("Goodbye!");
                break;
            }
            try {
                System.out.println(eval(line));
                updateState();
            } catch (ResponseException e) {
                System.out.println(e.getMessage());
            } catch (Exception e) {
                System.out.println("Something went wrong. Please try again.");
            }
        }
    }

    private void printPrompt() {
        if (state == State.SIGNED_OUT) {
            System.out.print("[SIGNED_OUT] >>> ");
        } else if (state == State.SIGNED_IN) {
            System.out.print("[SIGNED_IN] >>> ");
        } else {
            System.out.print("[IN_GAME] >>> ");
        }
    }

    private String eval(String line) throws ResponseException {
        if (state == State.SIGNED_OUT) {
            return prelogin.eval(line);
        } else if (state == State.SIGNED_IN) {
            return postlogin.eval(line);
        } else {
            return gameplay.eval(line);
        }
    }

    private void updateState() throws ResponseException {
        if (state == State.SIGNED_OUT && prelogin.getAuth() != null) {
            postlogin = new PostloginClient(facade, prelogin.getAuth().authToken());
            state = State.SIGNED_IN;
        } else if (state == State.SIGNED_IN && postlogin.isLoggedOut()) {
            prelogin.clearAuth();
            postlogin = null;
            state = State.SIGNED_OUT;
        } else if (state == State.SIGNED_IN && postlogin.getGameInformation() != null) {
            GameInformation information = postlogin.getGameInformation();
            gameplay = new GameplayClient(facade, prelogin.getAuth(), information);
            gameplay.connect();
            state = State.IN_GAME;
            postlogin.clearGameInformation();
        } else if (state == State.IN_GAME && gameplay.getGameInformation() == null) {
            state = State.SIGNED_IN;
            gameplay = null;
        }
    }
}