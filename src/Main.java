import java.util.ArrayList;
import java.util.HashMap;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) throws Exception {
        Scanner scanner = new Scanner(System.in);
        Board myBoard = new Board();

        Engine myEngine = new Engine();
        int depth = 6;
        int maxMoves = 200;

        // null = no human player, engine plays both sides (old behavior)
        // true = human plays White, false = human plays Black
        Boolean humanIsWhite = null;

        System.out.print("Play against the computer? (y/n): ");
        String playAnswer = scanner.nextLine().trim().toLowerCase();
        if (playAnswer.startsWith("y")) {
            String colorAnswer;
            while (true) {
                System.out.print("Which color would you like to play? (w/b): ");
                colorAnswer = scanner.nextLine().trim().toLowerCase();
                if (colorAnswer.startsWith("w")) {
                    humanIsWhite = true;
                    break;
                } else if (colorAnswer.startsWith("b")) {
                    humanIsWhite = false;
                    break;
                }
                System.out.println("Please enter 'w' or 'b'.");
            }
        }

        HashMap<Long, Integer> positionHistory = new HashMap<>();
        positionHistory.put(myBoard.getZobristHash(), 1);

        // Track moves and the final result for the PGN
        ArrayList<String> pgnMoves = new ArrayList<>();
        String matchResult = "*";

        myBoard.printBoard();

        for (int i = 0; i < maxMoves; i++) {
            boolean isWhite = myBoard.isWhiteTurn();

            if (myBoard.isCheckmate(isWhite)) {
                System.out.println((isWhite ? "Black" : "White") + " wins by checkmate.");
                matchResult = isWhite ? "0-1" : "1-0";
                break;
            }
            if (myBoard.isStalemate(isWhite)) {
                System.out.println("Draw by stalemate");
                matchResult = "1/2-1/2";
                break;
            }

            boolean isHumanTurn = (humanIsWhite != null) && (humanIsWhite == isWhite);

            Move best;
            if (isHumanTurn) {
                best = readHumanMove(scanner, myBoard, isWhite);
            } else {
                best = myEngine.findBestMove(myBoard, depth, isWhite);
            }

            // Generate SAN before making the move so disambiguation checks the correct position
            String san = moveToSAN(best, myBoard);
            String longAlgebraic = moveToLongAlgebraic(best);
            myBoard.makeMove(best);

            // Add check/checkmate symbols
            if (myBoard.isCheckmate(!isWhite)) {
                san += "#";
            } else if (myBoard.isInCheck(!isWhite)) {
                san += "+";
            }
            pgnMoves.add(san);

            long hash = myBoard.getZobristHash();
            if (positionHistory.containsKey(hash)) {
                positionHistory.put(hash, (positionHistory.get(hash) + 1));

                if (positionHistory.get(hash) == 3) {
                    System.out.println("Draw by repetition.");
                    matchResult = "1/2-1/2";
                    break;
                }
            } else {
                positionHistory.put(hash, 1);
            }

            System.out.println("\nMove " + (i + 1) + " (" + (isWhite ? "White" : "Black") + "): "
                    + san + "  [" + longAlgebraic + "]");
            myBoard.printBoard();
        }

        // --- PRINT THE PGN ---
        System.out.println("\n==================================");
        System.out.println("            GAME PGN");
        System.out.println("==================================");
        System.out.println("[Event \"Local Engine Match\"]");
        System.out.println("[Site \"Computer\"]");
        System.out.println("[White \"Engine\"]");
        System.out.println("[Black \"Engine\"]");
        System.out.println("[Result \"" + matchResult + "\"]\n");

        StringBuilder pgnString = new StringBuilder();
        for (int i = 0; i < pgnMoves.size(); i++) {
            if (i % 2 == 0) {
                pgnString.append((i / 2 + 1)).append(". "); // Add move number (1., 2., 3.)
            }
            pgnString.append(pgnMoves.get(i)).append(" ");
        }
        pgnString.append(matchResult);

        System.out.println(pgnString.toString());
        System.out.println("==================================\n");
    }

    // --- Human input handling ---

    private static Move readHumanMove(Scanner scanner, Board board, boolean isWhite) {
        ArrayList<Move> legalMoves = board.generateLegalMoves(isWhite);

        while (true) {
            System.out.print("Your move (long algebraic, e.g. e2e4, e7e8q, or 'moves' to list legal moves): ");
            String input = scanner.nextLine().trim().toLowerCase();

            if (input.equals("moves")) {
                for (Move m : legalMoves) {
                    System.out.print(moveToLongAlgebraic(m) + " ");
                }
                System.out.println();
                continue;
            }

            if (input.length() < 4) {
                System.out.println("Please enter a move like 'e2e4' or 'e7e8q'.");
                continue;
            }

            Integer startSquare = parseSquare(input.substring(0, 2));
            Integer targetSquare = parseSquare(input.substring(2, 4));

            if (startSquare == null || targetSquare == null) {
                System.out.println("Couldn't parse that square. Use a file a-h followed by a rank 1-8.");
                continue;
            }

            Character promoChar = (input.length() >= 5) ? input.charAt(4) : null;
            int requestedPromo = (promoChar != null) ? promoPieceIdFromChar(promoChar, isWhite) : 0;

            Move match = null;
            for (Move m : legalMoves) {
                if (m.startSquare != startSquare || m.targetSquare != targetSquare) continue;

                if (m.promotionPieceId != 0) {
                    int wanted = (requestedPromo != 0) ? requestedPromo
                            : (isWhite ? Board.WHITE_QUEEN : Board.BLACK_QUEEN);
                    if (m.promotionPieceId == wanted) {
                        match = m;
                        break;
                    }
                } else {
                    match = m;
                    break;
                }
            }

            if (match == null) {
                System.out.println("That's not a legal move. Type 'moves' to see all legal moves.");
                continue;
            }

            return match;
        }
    }

    private static Integer parseSquare(String algebraic) {
        if (algebraic.length() != 2) return null;
        char fileChar = algebraic.charAt(0);
        char rankChar = algebraic.charAt(1);
        if (fileChar < 'a' || fileChar > 'h') return null;
        if (rankChar < '1' || rankChar > '8') return null;
        int file = fileChar - 'a';
        int rank = rankChar - '1';
        return rank * 8 + file;
    }

    private static int promoPieceIdFromChar(char c, boolean isWhite) {
        switch (c) {
            case 'q': return isWhite ? Board.WHITE_QUEEN : Board.BLACK_QUEEN;
            case 'r': return isWhite ? Board.WHITE_ROOK : Board.BLACK_ROOK;
            case 'b': return isWhite ? Board.WHITE_BISHOP : Board.BLACK_BISHOP;
            case 'n': return isWhite ? Board.WHITE_KNIGHT : Board.BLACK_KNIGHT;
            default: return 0;
        }
    }

    private static String moveToLongAlgebraic(Move m) {
        String[] files = {"a", "b", "c", "d", "e", "f", "g", "h"};
        String start = files[m.startSquare % 8] + (m.startSquare / 8 + 1);
        String target = files[m.targetSquare % 8] + (m.targetSquare / 8 + 1);

        String promo = "";
        if (m.promotionPieceId != 0) {
            int promoType = (m.promotionPieceId - 1) % 6;
            char[] promoChars = {'p', 'n', 'b', 'r', 'q', 'k'};
            promo = String.valueOf(promoChars[promoType]);
        }

        return start + target + promo;
    }

    // --- SAN generation (unchanged) ---

    private static String moveToSAN(Move m, Board board) {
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