import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.SimpleFileServer;
import java.nio.file.Path;
import java.net.InetSocketAddress;
import java.io.OutputStream;
import java.util.ArrayList;

public class WebServer {
    public static void main(String[] args) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress(8000), 0);
        Board board = new Board();
        Engine engine = new Engine();

        server.createContext("/board", new BoardHandler(board));
        server.createContext("/", SimpleFileServer.createFileHandler(Path.of("public").toAbsolutePath()));
        server.createContext("/legalMoves", new LegalMovesHandler(board));
        server.createContext("/makeMove", new MakeMoveHandler(board));
        server.createContext("/newGame", new NewGameHandler(board));
        server.createContext("/engineMove", new EngineMoveHandler(board, engine));

        server.setExecutor(null);
        server.start();
    }

    static String buildBoardJson(Board board) {
        boolean isWhite = board.isWhiteTurn();

        StringBuilder sb = new StringBuilder();

        sb.append("{\"pieces\":[");
        for (int square = 0; square < 64; square++) {
            sb.append(board.getPieceAt(square));
            if (square < 63) {
                sb.append(",");
            }
        }
        sb.append("],\"whiteToMove\":");
        sb.append(isWhite);
        sb.append(",\"inCheck\":");
        sb.append(board.isInCheck(isWhite));
        sb.append(",\"checkmate\":");
        sb.append(board.isCheckmate(isWhite));
        sb.append(",\"stalemate\":");
        sb.append(board.isStalemate(isWhite));
        sb.append(",\"lastMoveFrom\":");
        sb.append((board.lastMove != null) ? board.lastMove.startSquare : -1);
        sb.append(",\"lastMoveTo\":");
        sb.append((board.lastMove != null) ? board.lastMove.targetSquare : -1);
        sb.append("}");

        return sb.toString();
    }

    static void sendResponse(HttpExchange exchange, String response) throws java.io.IOException {
        exchange.sendResponseHeaders(200, response.length());
        OutputStream os = exchange.getResponseBody();
        os.write(response.getBytes());
        os.close();
    }

    static String moveToSAN(Move m, Board board) {
        // 1. Handle Castling
        if (m.specialFlag == Move.CASTLE_KINGSIDE) return "O-O";
        if (m.specialFlag == Move.CASTLE_QUEENSIDE) return "O-O-O";

        String[] files = {"a", "b", "c", "d", "e", "f", "g", "h"};
        String startFile = files[m.startSquare % 8];
        String startRank = String.valueOf(m.startSquare / 8 + 1);
        String targetSquare = files[m.targetSquare % 8] + (m.targetSquare / 8 + 1);

        boolean isCapture = (m.capturedPieceId != 0 || m.specialFlag == Move.EN_PASSANT_CAPTURE);

        // Piece IDs are 1-6 for White, 7-12 for Black. This math extracts the exact type.
        int pieceType = (m.movedPieceId - 1) % 6;
        char[] pieceChars = {'P', 'N', 'B', 'R', 'Q', 'K'};
        char pieceChar = pieceChars[pieceType];

        StringBuilder san = new StringBuilder();

        if (pieceType == 0) {
            // 2. Handle Pawns
            if (isCapture) {
                san.append(startFile).append("x").append(targetSquare);
            } else {
                san.append(targetSquare);
            }
        } else {
            // 3. Handle Pieces
            san.append(pieceChar);

            // 4. Disambiguation (e.g., distinguishing between Rab1 and Rdb1)
            boolean isWhite = m.movedPieceId <= 6;
            ArrayList<Move> legalMoves = board.generateLegalMoves(isWhite);

            boolean needFile = false;
            boolean needRank = false;
            boolean isAmbiguous = false;

            // Extract the base piece type (0-5) to safely compare pieces
            int mPieceType = (m.movedPieceId - 1) % 6;

            for (Move altMove : legalMoves) {
                int altPieceType = (altMove.movedPieceId - 1) % 6;

                if (altPieceType == mPieceType &&
                    altMove.targetSquare == m.targetSquare &&
                    altMove.startSquare != m.startSquare) {

                    isAmbiguous = true;
                    if ((altMove.startSquare % 8) == (m.startSquare % 8)) {
                        needRank = true;
                    } else {
                        needFile = true;
                    }
                }
            }

            if (isAmbiguous) {
                if (needFile) san.append(startFile);
                if (needRank) san.append(startRank);
            }

            if (isCapture) {
                san.append("x");
            }
            san.append(targetSquare);
        }

        // 5. Handle Promotions
        if (m.promotionPieceId != 0) {
            int promoType = (m.promotionPieceId - 1) % 6;
            san.append("=").append(pieceChars[promoType]);
        }

        return san.toString();
    }
}

class BoardHandler implements HttpHandler {
    private Board board;

    public BoardHandler(Board board) {
        this.board = board;
    }

    @Override
    public void handle(HttpExchange exchange) throws java.io.IOException {
        synchronized (board) {
            String response = WebServer.buildBoardJson(board);
            WebServer.sendResponse(exchange, response);
        }
    }
}

class LegalMovesHandler implements HttpHandler {
    private Board board;

    public LegalMovesHandler(Board board) {
        this.board = board;
    }

    @Override
    public void handle(HttpExchange exchange) throws java.io.IOException {
        String query = exchange.getRequestURI().getQuery();
        int square = Integer.parseInt(query.split("=")[1]);
        String response;

        synchronized (board) {
            boolean isWhite = board.isWhiteTurn();
            ArrayList<Move> legalMoves = board.generateLegalMoves(isWhite);
            ArrayList<Move> startMoves = new ArrayList<>();

            for (Move m : legalMoves) {
                if (m.startSquare == square) {
                    startMoves.add(m);
                }
            }

            StringBuilder sb = new StringBuilder();
            sb.append("{\"targets\":[");

            for (int i = 0; i < startMoves.size(); i++) {
                Move move = startMoves.get(i);

                sb.append("{\"targetSquare\":");
                sb.append(move.targetSquare);
                sb.append(",\"promotionPieceId\":");
                sb.append(move.promotionPieceId);
                sb.append("}");

                if (i < startMoves.size() - 1) {
                    sb.append(",");
                }
            }
            sb.append("]}");

            response = sb.toString();
        }
        WebServer.sendResponse(exchange, response);
    }
}

class MakeMoveHandler implements HttpHandler {
    private Board board;

    public MakeMoveHandler(Board board) {
        this.board = board;
    }

    @Override
    public void handle(HttpExchange exchange) throws java.io.IOException {
        byte[] bodyBytes = exchange.getRequestBody().readAllBytes();
        String body = new String(bodyBytes);

        int startSquare = extractInt(body, "\"startSquare\":");
        int targetSquare = extractInt(body, "\"targetSquare\":");
        int promotionPieceId = extractInt(body, "\"promotionPieceId\":");
        String response;

        synchronized (board) {
            boolean isWhite = board.isWhiteTurn();
            ArrayList<Move> legalMoves = board.generateLegalMoves(isWhite);

            String san = "";
            for (Move m : legalMoves) {
                if (m.startSquare == startSquare && m.targetSquare == targetSquare && m.promotionPieceId == promotionPieceId) {
                    san = WebServer.moveToSAN(m, board);
                    board.makeMove(m);

                    if (board.isCheckmate(!isWhite)) {
                        san += "#";
                    } else if (board.isInCheck(!isWhite)) {
                        san += "+";
                    }

                    break;
                }
            }
            String boardJson = WebServer.buildBoardJson(board);
            response = boardJson.substring(0, boardJson.length() - 1) + ",\"san\":\"" + san + "\"}";
        }
        WebServer.sendResponse(exchange, response);
    }

    private int extractInt(String json, String key) {
        int keyIndex = json.indexOf(key);
        int endIndex = json.indexOf(",", keyIndex);
        if (endIndex == -1) {
            endIndex = json.indexOf("}", keyIndex);
        }

        return Integer.parseInt(json.substring(keyIndex + key.length(), endIndex));
    }
}

class NewGameHandler implements HttpHandler {
    private Board board;

    public NewGameHandler(Board board) {
        this.board = board;
    }

    @Override
    public void handle(HttpExchange exchange) throws java.io.IOException {
        String response;
        synchronized (board) {
            board.reset();
            response = WebServer.buildBoardJson(board);
        }
        WebServer.sendResponse(exchange, response);
    }
}

class EngineMoveHandler implements HttpHandler {
    private Board board;
    private Engine engine;

    public EngineMoveHandler(Board board, Engine engine) {
        this.board = board;
        this.engine = engine;
    }

    @Override
    public void handle(HttpExchange exchange) throws java.io.IOException {
        String response;
        synchronized (board) {
            boolean isWhite = board.isWhiteTurn();
            Move best = engine.findBestMove(board, 7, isWhite);

            if (best == null) {
                String boardJson = WebServer.buildBoardJson(board);
                response = boardJson.substring(0, boardJson.length() - 1) + ",\"san\":\"\"}";
            } else {
                String san = WebServer.moveToSAN(best, board);
                board.makeMove(best);

                if (board.isCheckmate(!isWhite)) {
                    san += "#";
                } else if (board.isInCheck(!isWhite)) {
                    san += "+";
                }

                String boardJson = WebServer.buildBoardJson(board);
                response = boardJson.substring(0, boardJson.length() - 1) + ",\"san\":\"" + san + "\"}";
            }
        }
        WebServer.sendResponse(exchange, response);
    }
}