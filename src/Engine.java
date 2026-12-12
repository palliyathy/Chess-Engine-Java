import java.util.ArrayList;
import java.util.HashMap;
import java.util.Random;

public class Engine {
    private static final Random random = new Random();
    private final PolyglotBook polyglotBook = new PolyglotBook();

    private static final int TT_EXACT = 0;
    private static final int TT_LOWER_BOUND = 1;
    private static final int TT_UPPER_BOUND = 2;

    private final HashMap<Long, TTEntry> transpositionTable = new HashMap<>();

    private static class TTEntry {
        final long hash;
        final int depth;
        final int score;
        final int flag;
        final Move bestMove;

        TTEntry(long hash, int depth, int score, int flag, Move bestMove) {
            this.hash = hash;
            this.depth = depth;
            this.score = score;
            this.flag = flag;
            this.bestMove = bestMove;
        }
    }

    private static final int[] PAWN_TABLE = {
        0, 0, 0, 0, 0, 0, 0, 0,
        5, 10, 10, -20, -20, 10, 10, 5,
        5, -5, -10, 0, 0, -10, -5, 5,
        0, 0, 0, 20, 20, 0, 0, 0,
        5, 5, 10, 25, 25, 10, 5, 5,
        10, 10, 20, 30, 30, 20, 10, 10,
        50, 50, 50, 50, 50, 50, 50, 50,
        0, 0, 0, 0, 0, 0, 0, 0
    };

    private static final int[] KNIGHT_TABLE = {
        -50, -40, -30, -30, -30, -30, -40, -50,
        -40, -20, 0, 5, 5, 0, -20, -40,
        -30, 5, 10, 15, 15, 10, 5, -30,
        -30, 0, 15, 20, 20, 15, 0, -30,
        -30, 5, 15, 20, 20, 15, 5, -30,
        -30, 0, 10, 15, 15, 10, 0, -30,
        -40, -20, 0, 0, 0, 0, -20, -40,
        -50, -40, -30, -30, -30, -30, -40, -50
    };

    private static final int[] BISHOP_TABLE = {
        -20, -10, -10, -10, -10, -10, -10, -20,
        -10, 5, 0, 0, 0, 0, 5, -10,
        -10, 10, 10, 10, 10, 10, 10, -10,
        -10, 0, 10, 10, 10, 10, 0, -10,
        -10, 5, 5, 10, 10, 5, 5, -10,
        -10, 0, 5, 10, 10, 5, 0, -10,
        -10, 0, 0, 0, 0, 0, 0, -10,
        -20, -10, -10, -10, -10, -10, -10, -20
    };

    private static final int[] ROOK_TABLE = {
        0, 0, 0, 5, 5, 0, 0, 0,
        -5, 0, 0, 0, 0, 0, 0, -5,
        -5, 0, 0, 0, 0, 0, 0, -5,
        -5, 0, 0, 0, 0, 0, 0, -5,
        -5, 0, 0, 0, 0, 0, 0, -5,
        -5, 0, 0, 0, 0, 0, 0, -5,
        5, 10, 10, 10, 10, 10, 10, 5,
        0, 0, 0, 0, 0, 0, 0, 0
    };

    private static final int[] QUEEN_TABLE = {
        -20, -10, -10, -5, -5, -10, -10, -20,
        -10, 0, 5, 0, 0, 0, 0, -10,
        -10, 5, 5, 5, 5, 5, 0, -10,
        0, 0, 5, 5, 5, 5, 0, -5,
        -5, 0, 5, 5, 5, 5, 0, -5,
        -10, 0, 5, 5, 5, 5, 0, -10,
        -10, 0, 0, 0, 0, 0, 0, -10,
        -20, -10, -10, -5, -5, -10, -10, -20
    };

    private static final int[] KING_TABLE_MIDDLEGAME  = {
        20, 30, 10, 0, 0, 10, 30, 20,
        20, 20, 0, 0, 0, 0, 20, 20,
        -10, -20, -20, -20, -20, -20, -20, -10,
        -20, -30, -30, -40, -40, -30, -30, -20,
        -30, -40, -40, -50, -50, -40, -40, -30,
        -30, -40, -40, -50, -50, -40, -40, -30,
        -30, -40, -40, -50, -50, -40, -40, -30,
        -30, -40, -40, -50, -50, -40, -40, -30,
    };

    private static final int[] KING_TABLE_ENDGAME = {
        -50, -30, -30, -30, -30, -30, -30, -50,
        -30, -30, 0, 0, 0, 0, -30, -30,
        -30, -10, 20, 30, 30, 20, -10, -30,
        -30, -10, 30, 40, 40, 30, -10, -30,
        -30, -10, 30, 40, 40, 30, -10, -30,
        -30, -10, 20, 30, 30, 20, -10, -30,
        -30, -20, -10, 0, 0, -10, -20, -30,
        -50, -40, -30, -20, -20, -30, -40, -50
    };

    public Engine() {}

    private int getValueFromTable(int square, int[] table, boolean isWhite) {
        if (isWhite) return table[square];
        int mirroredSquare = square ^ 56;
        return table[mirroredSquare];
    }

    private boolean isEndgame(Board board) {
        int remainingMajorMaterial =
            900 * (countPieces(board, Board.WHITE_QUEEN) + countPieces(board, Board.BLACK_QUEEN)) +
            500 * (countPieces(board, Board.WHITE_ROOK) + countPieces(board, Board.BLACK_ROOK));
        return remainingMajorMaterial <= 1300;
    }

    private int getValueForKing(Board board, int square, boolean isWhite) {
        int[] table = isEndgame(board) ? KING_TABLE_ENDGAME : KING_TABLE_MIDDLEGAME;
        return getValueFromTable(square, table, isWhite);
    }

    private int getValueForPiece(Board board, int pieceId, int square) {
        switch (pieceId) {
            case Board.WHITE_PAWN: return getValueFromTable(square, PAWN_TABLE, true);
            case Board.BLACK_PAWN: return getValueFromTable(square, PAWN_TABLE, false);
            case Board.WHITE_KNIGHT: return getValueFromTable(square, KNIGHT_TABLE, true);
            case Board.BLACK_KNIGHT: return getValueFromTable(square, KNIGHT_TABLE, false);
            case Board.WHITE_BISHOP: return getValueFromTable(square, BISHOP_TABLE, true);
            case Board.BLACK_BISHOP: return getValueFromTable(square, BISHOP_TABLE, false);
            case Board.WHITE_ROOK: return getValueFromTable(square, ROOK_TABLE, true);
            case Board.BLACK_ROOK: return getValueFromTable(square, ROOK_TABLE, false);
            case Board.WHITE_QUEEN: return getValueFromTable(square, QUEEN_TABLE, true);
            case Board.BLACK_QUEEN: return getValueFromTable(square, QUEEN_TABLE, false);
            case Board.WHITE_KING: return getValueForKing(board, square, true);
            case Board.BLACK_KING: return getValueForKing(board, square, false);
            default: return 0;
        }
    }

    private int sumPositionalValue(Board board, long bitboard, int pieceId) {
        int total = 0;
        while (bitboard != 0) {
            int square = Long.numberOfTrailingZeros(bitboard);
            total += getValueForPiece(board, pieceId, square);
            bitboard &= bitboard - 1;
        }
        return total;
    }

    private int countPieces(Board board, int pieceId) {
        return Long.bitCount(board.getPieceBitboard(pieceId));
    }

    private boolean hasNonPawnMaterial(Board board, boolean isWhite) {
        if (isWhite) {
            return countPieces(board, Board.WHITE_KNIGHT) + countPieces(board, Board.WHITE_BISHOP) +
                   countPieces(board, Board.WHITE_ROOK) + countPieces(board, Board.WHITE_QUEEN) > 0;
        } else {
            return countPieces(board, Board.BLACK_KNIGHT) + countPieces(board, Board.BLACK_BISHOP) +
                   countPieces(board, Board.BLACK_ROOK) + countPieces(board, Board.BLACK_QUEEN) > 0;
        }
    }

    public int evaluateBoard(Board board) {
        int whitePawns = 100 * countPieces(board, Board.WHITE_PAWN);
        int whiteKnights = 320 * countPieces(board, Board.WHITE_KNIGHT);
        int whiteBishops = 330 * countPieces(board, Board.WHITE_BISHOP);
        int whiteRooks = 500 * countPieces(board, Board.WHITE_ROOK);
        int whiteQueens = 900 * countPieces(board, Board.WHITE_QUEEN);

        int blackPawns = 100 * countPieces(board, Board.BLACK_PAWN);
        int blackKnights = 320 * countPieces(board, Board.BLACK_KNIGHT);
        int blackBishops = 330 * countPieces(board, Board.BLACK_BISHOP);
        int blackRooks = 500 * countPieces(board, Board.BLACK_ROOK);
        int blackQueens = 900 * countPieces(board, Board.BLACK_QUEEN);

        int whiteMaterial = whitePawns + whiteKnights + whiteBishops + whiteRooks + whiteQueens;
        int blackMaterial = blackPawns + blackKnights + blackBishops + blackRooks + blackQueens;

        int whitePositional =
            sumPositionalValue(board, board.getPieceBitboard(Board.WHITE_PAWN), Board.WHITE_PAWN) +
            sumPositionalValue(board, board.getPieceBitboard(Board.WHITE_KNIGHT), Board.WHITE_KNIGHT) +
            sumPositionalValue(board, board.getPieceBitboard(Board.WHITE_BISHOP), Board.WHITE_BISHOP) +
            sumPositionalValue(board, board.getPieceBitboard(Board.WHITE_ROOK), Board.WHITE_ROOK) +
            sumPositionalValue(board, board.getPieceBitboard(Board.WHITE_QUEEN), Board.WHITE_QUEEN) +
            sumPositionalValue(board, board.getPieceBitboard(Board.WHITE_KING), Board.WHITE_KING);

        int blackPositional =
            sumPositionalValue(board, board.getPieceBitboard(Board.BLACK_PAWN), Board.BLACK_PAWN) +
            sumPositionalValue(board, board.getPieceBitboard(Board.BLACK_KNIGHT), Board.BLACK_KNIGHT) +
            sumPositionalValue(board, board.getPieceBitboard(Board.BLACK_BISHOP), Board.BLACK_BISHOP) +
            sumPositionalValue(board, board.getPieceBitboard(Board.BLACK_ROOK), Board.BLACK_ROOK) +
            sumPositionalValue(board, board.getPieceBitboard(Board.BLACK_QUEEN), Board.BLACK_QUEEN) +
            sumPositionalValue(board, board.getPieceBitboard(Board.BLACK_KING), Board.BLACK_KING);

        return (whiteMaterial - blackMaterial) + (whitePositional - blackPositional);
    }

    private static final int[] PIECE_VALUES = {0, 100, 320, 330, 500, 900, 0, 100, 320, 330, 500, 900, 0};

    private static final int MAX_DEPTH = 64;
    private final Move[][] killerMoves = new Move[MAX_DEPTH][2];

    private final ArrayList<Move> captureBuffer = new ArrayList<>();
    private final ArrayList<Move> quietBuffer = new ArrayList<>();

    private void addKiller(int depth, Move m) {
        if (depth >= MAX_DEPTH) return;
        if (killerMoves[depth][0] != null && killerMoves[depth][0].startSquare == m.startSquare
                && killerMoves[depth][0].targetSquare == m.targetSquare) return;
        killerMoves[depth][1] = killerMoves[depth][0];
        killerMoves[depth][0] = m;
    }

    private boolean movesEqual(Move a, Move b) {
        if (a == null || b == null) return false;
        return a.startSquare == b.startSquare
            && a.targetSquare == b.targetSquare
            && a.promotionPieceId == b.promotionPieceId;
    }

    private ArrayList<Move> orderMoves(ArrayList<Move> moves, Move ttBestMove, int depth) {
        captureBuffer.clear();
        quietBuffer.clear();
        ArrayList<Move> orderedMoves = new ArrayList<>();

        Move killer1 = (depth >= 0 && depth < MAX_DEPTH) ? killerMoves[depth][0] : null;
        Move killer2 = (depth >= 0 && depth < MAX_DEPTH) ? killerMoves[depth][1] : null;

        // Resolve possibly-stale references (from a TT hash collision, or a killer move
        // stored for a completely different position) against the CURRENT legal moves.
        // Only trust them if they actually correspond to a real move in this position.
        Move resolvedTTMove = null;
        Move resolvedKiller1 = null;
        Move resolvedKiller2 = null;
        for (Move m : moves) {
            if (resolvedTTMove == null && movesEqual(m, ttBestMove)) resolvedTTMove = m;
            if (resolvedKiller1 == null && movesEqual(m, killer1)) resolvedKiller1 = m;
            if (resolvedKiller2 == null && movesEqual(m, killer2)) resolvedKiller2 = m;
        }

        for (Move m : moves) {
            if (m.capturedPieceId != 0) {
                captureBuffer.add(m);
            } else {
                quietBuffer.add(m);
            }
        }

        captureBuffer.sort((a, b) -> {
            int scoreA = PIECE_VALUES[a.capturedPieceId] * 10 - PIECE_VALUES[a.movedPieceId];
            int scoreB = PIECE_VALUES[b.capturedPieceId] * 10 - PIECE_VALUES[b.movedPieceId];
            return scoreB - scoreA;
        });

        if (resolvedTTMove != null) {
            orderedMoves.add(resolvedTTMove);
        }

        for (Move m : captureBuffer) {
            if (m == resolvedTTMove) continue;
            orderedMoves.add(m);
        }

        if (resolvedKiller1 != null && resolvedKiller1 != resolvedTTMove) {
            orderedMoves.add(resolvedKiller1);
        }
        if (resolvedKiller2 != null && resolvedKiller2 != resolvedTTMove && resolvedKiller2 != resolvedKiller1) {
            orderedMoves.add(resolvedKiller2);
        }

        for (Move m : quietBuffer) {
            if (m == resolvedTTMove || m == resolvedKiller1 || m == resolvedKiller2) continue;
            orderedMoves.add(m);
        }

        return orderedMoves;
    }

    public int minimax(Board board, int depth, boolean isWhite, int alpha, int beta) {
        if (depth <= 0) {
            return quiescenceSearch(board, alpha, beta, isWhite, 4);
        }

        long hash = board.getZobristHash();
        int origAlpha = alpha;

        TTEntry entry = transpositionTable.get(hash);
        if (entry != null && entry.depth >= depth) {
            if (entry.flag == TT_EXACT) return entry.score;
            if (entry.flag == TT_LOWER_BOUND && entry.score >= beta) return entry.score;
            if (entry.flag == TT_UPPER_BOUND && entry.score <= alpha) return entry.score;
        }

        Move ttBestMove = (entry != null) ? entry.bestMove : null;

        // Null move pruning
        if (depth >= 3 && !board.isInCheck(isWhite) && !isEndgame(board) && hasNonPawnMaterial(board, isWhite)) {
            board.makeNullMove();
            int nullScore = minimax(board, depth - 3, !isWhite, alpha, beta);
            board.unmakeNullMove();

            if (isWhite) {
                if (nullScore >= beta) return beta;
            } else {
                if (nullScore <= alpha) return alpha;
            }
        }

        int legalMovesCount = 0;
        Move bestMove = null;

        if (isWhite) {
            int maxScore = -999999;
            ArrayList<Move> moves = orderMoves(board.generateMoves(isWhite), ttBestMove, depth);

            for (Move m : moves) {
                board.makeMove(m);
                if (board.isInCheck(isWhite)) {
                    board.unmakeMove(m);
                    continue;
                }

                legalMovesCount++;

                int score;
                if (depth - 1 == 0) {
                    score = quiescenceSearch(board, alpha, beta, !isWhite, 4);
                } else {
                    score = minimax(board, depth - 1, !isWhite, alpha, beta);
                }

                board.unmakeMove(m);

                if (score > maxScore) {
                    maxScore = score;
                    bestMove = m;
                }
                if (maxScore > alpha) {
                    alpha = maxScore;
                }
                if (alpha >= beta) {
                    if (m.capturedPieceId == 0 && m.promotionPieceId == 0) {
                        addKiller(depth, m);
                    }
                    break;
                }
            }

            if (legalMovesCount == 0) {
                if (board.isInCheck(isWhite)) {
                    return -999999 - depth; 
                } else {
                    return 0;
                }
            }

            int flag;
            if (maxScore <= origAlpha) flag = TT_UPPER_BOUND;
            else if (maxScore >= beta) flag = TT_LOWER_BOUND;
            else flag = TT_EXACT;
            transpositionTable.put(hash, new TTEntry(hash, depth, maxScore, flag, bestMove));

            return maxScore;
        } else {
            int minScore = 999999; // FIXED: Changed 99999 to 999999
            ArrayList<Move> moves = orderMoves(board.generateMoves(isWhite), ttBestMove, depth);

            for (Move m : moves) {
                board.makeMove(m);
                if (board.isInCheck(isWhite)) {
                    board.unmakeMove(m);
                    continue;
                }

                legalMovesCount++;

                int score;
                if (depth - 1 == 0) {
                    score = quiescenceSearch(board, alpha, beta, !isWhite, 4);
                } else {
                    score = minimax(board, depth - 1, !isWhite, alpha, beta);
                }

                board.unmakeMove(m);

                if (score < minScore) {
                    minScore = score;
                    bestMove = m;
                }
                if (minScore < beta) {
                    beta = minScore;
                }
                if (alpha >= beta) {
                    if (m.capturedPieceId == 0 && m.promotionPieceId == 0) {
                        addKiller(depth, m);
                    }
                    break;
                }
            }

            if (legalMovesCount == 0) {
                if (board.isInCheck(isWhite)) {
                    return 999999 + depth; 
                } else {
                    return 0;
                }
            }

            int flag;
            if (minScore <= origAlpha) flag = TT_UPPER_BOUND;
            else if (minScore >= beta) flag = TT_LOWER_BOUND;
            else flag = TT_EXACT;
            transpositionTable.put(hash, new TTEntry(hash, depth, minScore, flag, bestMove));

            return minScore;
        }
    }

public Move findBestMove(Board board, int depth, boolean isWhite) {
    // 1. Check Polyglot Opening Book first
    Move bookMove = polyglotBook.getBookMove(board, "Performance.bin");
    if (bookMove != null) {
        System.out.println("Book Move Played from Performance.bin!");
        return bookMove;
    }

    if (isEndgame(board)) {
        depth = depth + 4;
    }

    // 2. Clear transposition table for root search
    transpositionTable.clear();
    long hash = board.getZobristHash();

    TTEntry rootEntry = transpositionTable.get(hash);
    Move ttBestMove = (rootEntry != null) ? rootEntry.bestMove : null;

    ArrayList<Move> legalMoves = board.generateLegalMoves(isWhite);
    ArrayList<Move> moves = orderMoves(legalMoves, ttBestMove, depth);
    
    if (moves.isEmpty()) {
        return null;
    }

    ArrayList<Move> bestMoves = new ArrayList<>();
    int bestScore = isWhite ? -999999 : 999999;

    for (Move m : moves) {
        board.makeMove(m);
        if (board.isInCheck(isWhite)) {
            board.unmakeMove(m);
            continue;
        }

        int score = minimax(board, depth - 1, !isWhite, -999999, 999999);
        board.unmakeMove(m);

        if ((isWhite && score > bestScore) || (!isWhite && score < bestScore)) {
            bestScore = score;
            bestMoves.clear();
            bestMoves.add(m);
        } else if (score == bestScore) {
            bestMoves.add(m);
        }
    }

    if (bestMoves.isEmpty()) {
        return null;
    }

    Move chosen = bestMoves.get(random.nextInt(bestMoves.size()));
    transpositionTable.put(hash, new TTEntry(hash, depth, bestScore, TT_EXACT, chosen));
    return chosen;
}
    private int quiescenceSearch(Board board, int alpha, int beta, boolean isWhite, int qDepth) {
        int standPat = evaluateBoard(board);

        if (isWhite) {
            if (standPat >= beta) return beta;
            if (standPat > alpha) alpha = standPat;
        } else {
            if (standPat <= alpha) return alpha;
            if (standPat < beta) beta = standPat;
        }

        if (qDepth <= 0) return isWhite ? alpha : beta;

        ArrayList<Move> captures = board.generateCaptureMoves(isWhite);

        for (Move capture : captures) {
            board.makeMove(capture);
            if (board.isInCheck(isWhite)) {
                board.unmakeMove(capture);
                continue;
            }

            int score = quiescenceSearch(board, alpha, beta, !isWhite, qDepth - 1);
            board.unmakeMove(capture);

            if (isWhite) {
                if (score >= beta) return beta;
                if (score > alpha) alpha = score;
            } else {
                if (score <= alpha) return alpha;
                if (score < beta) beta = score;
            }
        }

        return isWhite ? alpha : beta;
    }
}