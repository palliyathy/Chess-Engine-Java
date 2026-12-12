import java.util.ArrayList;

public class BookHashGenerator {
    public static void main(String[] args) {
        Board board = new Board();

        
        // Fill this in with one line's moves, in order, coordinate notation.
        // Example: Italian Game through move 3
        String[] moveStrings = {
            "e2e4", "e7e5",
            "g1f3", "b8c6",
            "f1b5", "g8f6",
            "e1g1", "f6e4",
            "f1e1"
        };

        System.out.println("Starting position hash: " + board.getZobristHash());

        for (String moveStr : moveStrings) {
            int startSquare = squareFromString(moveStr.substring(0, 2));
            int targetSquare = squareFromString(moveStr.substring(2, 4));

            Move matchedMove = findMatchingMove(board, startSquare, targetSquare);
            if (matchedMove == null) {
                System.out.println("ERROR: no legal move found for " + moveStr
                    + " — check your move list or board state.");
                return;
            }

            board.makeMove(matchedMove);
            System.out.println("After " + moveStr + ": hash = " + board.getZobristHash());
        }
    }

    private static Move findMatchingMove(Board board, int startSquare, int targetSquare) {
        boolean isWhite = board.isWhiteTurn();
        ArrayList<Move> legalMoves = board.generateLegalMoves(isWhite);

        for (Move m : legalMoves) {
            if (m.startSquare == startSquare && m.targetSquare == targetSquare) {
                return m; // NOTE: see promotion caveat below
            }
        }
        return null;
    }

    private static int squareFromString(String square) {
        int file = square.charAt(0) - 'a';
        int rank = square.charAt(1) - '1';
        return rank * 8 + file;
    }
}