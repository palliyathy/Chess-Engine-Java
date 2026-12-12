import java.util.ArrayList;
import java.util.Collections;
import java.util.Random;

public class Board {
    private static final String PIECE_CHARS = " PNBRQKpnbrqk";

    public static final int WHITE_KINGSIDE = 1; // 0001
    public static final int WHITE_QUEENSIDE = 2; // 0010
    public static final int BLACK_KINGSIDE = 4; // 0100
    public static final int BLACK_QUEENSIDE = 8; // 1000

    public static final int[] CASTLING_MASK = new int[64];

    public static final long[][] zobristTable = new long[13][64];
    public static long zobristBlackToMove;


    public static final long[] zobristCastling = new long[16]; // one per castlingRights bitmask value
    public static final long[] zobristEnPassantFile = new long[8]; // one per file a-h

    static {
        Random zobristRandom = new Random(2010L);
        for (int pieceType = 1; pieceType <= 12; pieceType++) {
            for (int square = 0; square <= 63; square++) {
                zobristTable[pieceType][square] = zobristRandom.nextLong();
            }
        }
        zobristBlackToMove = zobristRandom.nextLong();
        for (int i = 0; i < 16; i++) zobristCastling[i] = zobristRandom.nextLong();
        for (int i = 0; i < 8; i++) zobristEnPassantFile[i] = zobristRandom.nextLong();
    }

    static {
        for (int i = 0; i < 64; i++) {
            CASTLING_MASK[i] = 15; // 1111 (Interacting with any normal square changes nothing)
        }

        // --- WHITE RIGHTS ---
        // a1 (Square 0): White Queenside Rook. Strips WQ (15 - 2 = 13)
        CASTLING_MASK[0] = 13; 
        
        // e1 (Square 4): White King. Strips WK and WQ (15 - 1 - 2 = 12)
        CASTLING_MASK[4] = 12; 
        
        // h1 (Square 7): White Kingside Rook. Strips WK (15 - 1 = 14)
        CASTLING_MASK[7] = 14; 

        // --- BLACK RIGHTS ---
        // a8 (Square 56): Black Queenside Rook. Strips BQ (15 - 8 = 7)
        CASTLING_MASK[56] = 7; 
        
        // e8 (Square 60): Black King. Strips BK and BQ (15 - 4 - 8 = 3)
        CASTLING_MASK[60] = 3; 
        
        // h8 (Square 63): Black Kingside Rook. Strips BK (15 - 4 = 11)
        CASTLING_MASK[63] = 11;
    }

    private int castlingRights = 15; // 1111 for new game 



    public static final int WHITE_PAWN = 1;
    public static final int WHITE_KNIGHT = 2;
    public static final int WHITE_BISHOP = 3;
    public static final int WHITE_ROOK = 4;
    public static final int WHITE_QUEEN = 5;
    public static final int WHITE_KING = 6;
    public static final int BLACK_PAWN = 7;
    public static final int BLACK_KNIGHT = 8;
    public static final int BLACK_BISHOP = 9;
    public static final int BLACK_ROOK = 10;
    public static final int BLACK_QUEEN = 11;
    public static final int BLACK_KING = 12;
    private long[] pieces = new long[13];

    
    private long whiteCombined;
    private long blackCombined;
    private long allCombined;

    private final ArrayList<Move> generateBuffer = new ArrayList<>();
    private final ArrayList<Move> legalBuffer = new ArrayList<>();

    private final long[] knightAttacks = new long[64];
    private final long[] kingAttacks = new long[64];

    private boolean isWhiteTurn;
    private int enPassantTarget;
    private long currentHash;

    public Move lastMove;

    private static final long START_WHITE_PAWNS = (1L << 8) | (1L << 9) | (1L << 10) | (1L << 11) | (1L << 12) | (1L << 13) | (1L << 14) | (1L << 15);
    private static final long START_WHITE_KNIGHTS = (1L << 1) | (1L << 6);
    private static final long START_WHITE_BISHOPS = (1L << 2) | (1L << 5);
    private static final long START_WHITE_ROOKS = 1L | (1L << 7);
    private static final long START_WHITE_QUEEN = 1L << 3;
    private static final long START_WHITE_KING = 1L << 4;

    private static final long START_BLACK_PAWNS = START_WHITE_PAWNS << 40;
    private static final long START_BLACK_KNIGHTS = START_WHITE_KNIGHTS << 56;
    private static final long START_BLACK_BISHOPS = START_WHITE_BISHOPS << 56;
    private static final long START_BLACK_ROOKS = START_WHITE_ROOKS << 56;
    private static final long START_BLACK_QUEEN = START_WHITE_QUEEN << 56;
    private static final long START_BLACK_KING = START_WHITE_KING << 56;

    

    // Keeps pieces from wrapping to the right
    private static final long NOT_A_FILE = 0xfefefefefefefefeL; 
    private static final long NOT_AB_FILE = 0xfcfcfcfcfcfcfcfcL;

    // Keeps pieces from wrapping to the left
    private static final long NOT_H_FILE = 0x7f7f7f7f7f7f7f7fL;
    private static final long NOT_GH_FILE = 0x3f3f3f3f3f3f3f3fL;

    // Masks for pawn double pushes
    private static final long RANK_4 = 0x00000000FF000000L;
    private static final long RANK_5 = 0x000000FF00000000L;


    public Board() {
        reset();

        for (int i = 0; i < 64; i++) {
            knightAttacks[i] = calculateKnightAttack(i);
            kingAttacks[i] = calculateKingAttack(i);
        }
    }

    public void reset() {
        pieces[WHITE_PAWN] = START_WHITE_PAWNS;
        pieces[WHITE_KNIGHT] = START_WHITE_KNIGHTS;
        pieces[WHITE_BISHOP] = START_WHITE_BISHOPS;
        pieces[WHITE_ROOK] = START_WHITE_ROOKS;
        pieces[WHITE_QUEEN] = START_WHITE_QUEEN;
        pieces[WHITE_KING] = START_WHITE_KING;
        pieces[BLACK_PAWN] = START_BLACK_PAWNS;
        pieces[BLACK_KNIGHT] = START_BLACK_KNIGHTS;
        pieces[BLACK_BISHOP] = START_BLACK_BISHOPS;
        pieces[BLACK_ROOK] = START_BLACK_ROOKS;
        pieces[BLACK_QUEEN] = START_BLACK_QUEEN;
        pieces[BLACK_KING] = START_BLACK_KING;

        isWhiteTurn = true;
        enPassantTarget = -1;
        lastMove = null;
        castlingRights = 15;

        updateOccupancy();
        currentHash = computeHashFromScratch();
    }

    public int getCastlingRights() {
        return castlingRights;
    }

    public int getEnPassantTarget() {
        return enPassantTarget;
    }

    // Only used once, at construction. After this, currentHash is maintained
    // incrementally in makeMove/unmakeMove/makeNullMove/unmakeNullMove.
    private long computeHashFromScratch() {
        long hash = 0;
        for (int pieceType = 1; pieceType <= 12; pieceType++) {
            long bitboard = pieces[pieceType];
            while (bitboard != 0) {
                int square = Long.numberOfTrailingZeros(bitboard);
                bitboard &= (bitboard - 1);
                hash ^= zobristTable[pieceType][square];
            }
        }
        if (!isWhiteTurn) hash ^= zobristBlackToMove;
        hash ^= zobristCastling[castlingRights];
        if (enPassantTarget != -1) hash ^= zobristEnPassantFile[enPassantTarget % 8];
        return hash;
    }



    public boolean isWhiteTurn() {
        return isWhiteTurn;
    }

    public long getPieceBitboard(int pieceId) {
        return pieces[pieceId];
    }


    public long getZobristHash() {
        return currentHash;
    }


    private long calculateKnightAttack(int square) {
        long knight = 1L << square;
        long attacks = 0L;

        long up2right1 = (knight << 17) & NOT_A_FILE;
        long up2left1 = (knight << 15) & NOT_H_FILE;
        long up1right2 = (knight << 10) & NOT_AB_FILE;
        long up1left2 = (knight << 6) & NOT_GH_FILE;
        long down2right1 = (knight >>> 15) & NOT_A_FILE;
        long down2left1 = (knight >>> 17) & NOT_H_FILE;
        long down1right2 = (knight >>> 6) & NOT_AB_FILE;
        long down1left2 = (knight >>> 10) & NOT_GH_FILE;
        
        attacks |= up2right1 | up2left1 | up1right2 | up1left2 | down2right1 | down2left1 | down1right2 | down1left2;

        return attacks;
    }

    public long getKnightAttacks(int square) {
        return knightAttacks[square];
    }

    public long getValidKnightMove(int square, boolean isWhite) {
        long rawMoves = getKnightAttacks(square);
        if (isWhite) {
            return rawMoves & ~whiteCombined;
        } else {
            return rawMoves & ~blackCombined;
        }
    }

    private long calculateKingAttack(int square) {
        long king = 1L << square;
        long attacks = 0L;

        long up = king << 8;
        long down = king >>> 8;
        long left = (king >>> 1) & NOT_H_FILE;
        long right = (king << 1) & NOT_A_FILE;
        long upLeft = (king << 7) & NOT_H_FILE;
        long upRight = (king << 9) & NOT_A_FILE;
        long downLeft = (king >>> 9) & NOT_H_FILE;
        long downRight = (king >>> 7) & NOT_A_FILE;

        attacks |= up | down | left | right | upLeft | upRight | downLeft | downRight;

        return attacks;
    }

    public long getKingAttacks(int square) {
        return kingAttacks[square];
    }

    public long getValidKingMove(int square, boolean isWhite) {
        if (isWhite) {
            return getKingAttacks(square) & ~whiteCombined;
        } else {
            return getKingAttacks(square) & ~blackCombined;
        }
    }
    
    public long getValidPawnMoves(boolean isWhite) {
        if (isWhite) {
            long singlePushes = (pieces[WHITE_PAWN] << 8) & ~allCombined;
            long doublePushes = (singlePushes << 8) & ~allCombined & RANK_4;
            long captureLeft = (pieces[WHITE_PAWN] << 7) & blackCombined & NOT_H_FILE;
            long captureRight = (pieces[WHITE_PAWN] << 9) & blackCombined & NOT_A_FILE;
            return singlePushes | doublePushes | captureLeft | captureRight;
        } else {
            long singlePushes = (pieces[BLACK_PAWN] >>> 8) & ~allCombined;
            long doublePushes = (singlePushes >>> 8) & ~allCombined & RANK_5;
            long captureLeft = (pieces[BLACK_PAWN] >>> 9) & whiteCombined & NOT_H_FILE;
            long captureRight = (pieces[BLACK_PAWN] >>> 7) & whiteCombined & NOT_A_FILE;
            return singlePushes | doublePushes | captureLeft | captureRight;
        }
    }

    public long getRookAttacks(int square, long allCombined) {
        long ray = 1L << square;
        long attacks = 0L;

        // Up Slide
        for (int i = 0; i < 7; i++) {
            ray <<= 8;
            if (ray == 0L) {
                break;
            }
            attacks |= ray;
            if ((ray & allCombined) != 0) {
                break;
            }
        }

        // Down Slide
        ray = 1L << square;
        for (int i = 0; i < 7; i++) {
            ray >>>= 8;
            if (ray == 0L) {
                break;
            }
            attacks |= ray;
            if ((ray & allCombined) != 0) {
                break;
            }
        }

        // Left Slide
        ray = 1L << square;
        for (int i = 0; i < 7; i++) {
            ray >>>= 1;
            if ((ray & NOT_H_FILE) == 0) {
                break;
            }
            attacks |= ray;
            if((ray & allCombined) != 0) {
                break;
            }
        }

        // Right Slide
        ray = 1L << square;
        for(int i = 0; i < 7; i++) {
            ray <<= 1;
            if ((ray & NOT_A_FILE) == 0) {
                break;
            }
            attacks |= ray;
            if ((ray & allCombined) != 0) {
                break;
            }
        }

        return attacks;
    }

    public long getBishopAttacks(int square, long allCombined) {
        long ray = 1L << square;
        long attacks = 0L;

        // Up Left Diagonal
        for (int i = 0; i < 7; i++) {
            ray <<= 7;
            if ((ray & NOT_H_FILE) == 0 || ray == 0L) {
                break;
            }
            attacks |= ray;
            if ((ray & allCombined) != 0) {
                break;
            }
        }

        // Up Right Diagonal
        ray = 1L << square;
        for (int i = 0; i < 7; i++) {
            ray <<= 9;
            if((ray & NOT_A_FILE) == 0 || ray == 0L) {
                break;
            }
            attacks |= ray;
            if((ray & allCombined) != 0) {
                break;
            }
        }

        // Down Left Diagonal
        ray = 1L << square;
        for(int i = 0; i < 7; i++) {
            ray >>>= 9;
            if ((ray & NOT_H_FILE) == 0 || ray == 0L) {
                break;
            }
            attacks |= ray;
            if ((ray & allCombined) != 0) {
                break;
            }
        }

        // Down Right Diagonal
        ray = 1L << square;
        for(int i = 0; i < 7; i++) {
            ray >>>= 7;
            if ((ray & NOT_A_FILE) == 0 || ray == 0L) {
                break;
            }
            attacks |= ray;
            if ((ray & allCombined) != 0) {
                break;
            }
        }

        return attacks;
    }

    public long getQueenAttacks(int square, long allCombined) {
        return getRookAttacks(square, allCombined) | getBishopAttacks(square, allCombined);
    }

    public long getValidRookMoves(int square, boolean isWhite) {
        if (isWhite) {
            return getRookAttacks(square, allCombined) & ~whiteCombined;
        } else {
            return getRookAttacks(square, allCombined) & ~blackCombined;
        }
    }

    public long getValidBishopMoves(int square, boolean isWhite) {
        if (isWhite) {
            return getBishopAttacks(square, allCombined) & ~whiteCombined;
        } else {
            return getBishopAttacks(square, allCombined) & ~blackCombined;
        }
    }

    public long getValidQueenMoves(int square, boolean isWhite) {
        if (isWhite) {
            return getQueenAttacks(square, allCombined) & ~whiteCombined;
        } else {
            return getQueenAttacks(square, allCombined) & ~blackCombined;
        }
    }

    public boolean isSquareAttacked(int square, boolean byWhite) {
        long squareMask = 1L << square;

        if (byWhite) {
            if (((squareMask >>> 9) & NOT_H_FILE & pieces[WHITE_PAWN]) != 0) {
                return true;
            } else if (((squareMask >>> 7) & NOT_A_FILE & pieces[WHITE_PAWN]) != 0) {
                return true;
            } else if ((getKnightAttacks(square) & pieces[WHITE_KNIGHT]) != 0) {
                return true;
            } else if ((getBishopAttacks(square, allCombined) & (pieces[WHITE_BISHOP] | pieces[WHITE_QUEEN])) != 0) {
                return true;
            } else if ((getRookAttacks(square, allCombined) & (pieces[WHITE_ROOK] | pieces[WHITE_QUEEN])) != 0) {
                return true;
            } else if ((getKingAttacks(square) & pieces[WHITE_KING]) != 0) {
                return true;
            } else {
                return false;
            }

        } else {
            if (((squareMask << 7) & NOT_H_FILE & pieces[BLACK_PAWN]) != 0) {
                return true;
            } else if (((squareMask << 9) & NOT_A_FILE & pieces[BLACK_PAWN]) != 0) {
                return true;
            } else if ((getKnightAttacks(square) & pieces[BLACK_KNIGHT]) != 0) {
                return true;
            } else if ((getBishopAttacks(square, allCombined) & (pieces[BLACK_BISHOP] | pieces[BLACK_QUEEN])) != 0) {
                return true;
            } else if ((getRookAttacks(square, allCombined) & (pieces[BLACK_ROOK] | pieces[BLACK_QUEEN])) != 0) {
                return true;
            } else if ((getKingAttacks(square) & pieces[BLACK_KING]) != 0) {
                return true;
            } else {
                return false;
            }
        }
    }





    private void updateOccupancy() {
        whiteCombined = 0L;
        blackCombined = 0L;
        for (int i = WHITE_PAWN; i <= WHITE_KING; i++) {
            whiteCombined |= pieces[i];
        }
        for (int i = BLACK_PAWN; i <= BLACK_KING; i++) {
            blackCombined |= pieces[i];
        }
        allCombined = whiteCombined | blackCombined;
    }

    public void printBitboard(long bitboard) {
        for (int rank = 7; rank >= 0; rank--) {
            for (int file = 0; file <= 7; file++){
                int index = (rank * 8) + file;
                
                if ((bitboard & (1L << index)) != 0) {
                    System.out.print("1 ");
                } else {
                    System.out.print(". ");
                }
            }
            System.out.println();
        }
    }

    public long applyMove(long bitboard, int startSquare, int targetSquare) {
        long startMask = 1L << startSquare;
        long targetMask = 1L << targetSquare;
        long moveMask = startMask | targetMask;
        long newBitboard = bitboard ^ moveMask;

        return newBitboard;
    }


    public int getPieceAt(int square) {
        long mask = 1L << square;

        for (int i = WHITE_PAWN; i <= BLACK_KING; i++) {
            if ((pieces[i] & mask) != 0) {
                return i;
            }
        }
        return 0;
    }

    public void makeMove(Move m) {
        m.previousHash = currentHash;

        m.previousLastMove = this.lastMove;

        int realTarget;
        if (m.specialFlag == Move.EN_PASSANT_CAPTURE) {
            if (m.targetSquare >= 40 && m.targetSquare <= 47) {
                realTarget = m.targetSquare - 8;
            } else {
                realTarget = m.targetSquare + 8;
            }
        } else {
            realTarget = m.targetSquare;
        }

        m.capturedPieceId = getPieceAt(realTarget);

        if (m.capturedPieceId != 0) {
            pieces[m.capturedPieceId] ^= (1L << realTarget);
            currentHash ^= zobristTable[m.capturedPieceId][realTarget];
        }

        m.previousEnPassantTarget = enPassantTarget;
        if (enPassantTarget != -1) {
            currentHash ^= zobristEnPassantFile[enPassantTarget % 8];
        }
        if (m.specialFlag == Move.DOUBLE_PAWN_PUSH) {
            enPassantTarget = (m.startSquare + m.targetSquare) / 2;
            currentHash ^= zobristEnPassantFile[enPassantTarget % 8];
        } else {
            enPassantTarget = -1;
        }

        m.previousCastlingRights = castlingRights;
        currentHash ^= zobristCastling[castlingRights];
        castlingRights &= CASTLING_MASK[m.startSquare];
        castlingRights &= CASTLING_MASK [m.targetSquare];
        currentHash ^= zobristCastling[castlingRights];

        currentHash ^= zobristTable[m.movedPieceId][m.startSquare];
        if (m.promotionPieceId != 0) {
            pieces[m.movedPieceId] ^= (1L << m.startSquare);
            pieces[m.promotionPieceId] |= (1L << m.targetSquare);
            currentHash ^= zobristTable[m.promotionPieceId][m.targetSquare];
        } else {
            pieces[m.movedPieceId] = applyMove(pieces[m.movedPieceId], m.startSquare, m.targetSquare);
            currentHash ^= zobristTable[m.movedPieceId][m.targetSquare];
        }

        if (m.specialFlag == Move.CASTLE_KINGSIDE) {
            if (m.movedPieceId == WHITE_KING) {
                pieces[WHITE_ROOK] = applyMove(pieces[WHITE_ROOK], 7, 5);
                currentHash ^= zobristTable[WHITE_ROOK][7];
                currentHash ^= zobristTable[WHITE_ROOK][5];
            } else {
                pieces[BLACK_ROOK] = applyMove(pieces[BLACK_ROOK], 63, 61);
                currentHash ^= zobristTable[BLACK_ROOK][63];
                currentHash ^= zobristTable[BLACK_ROOK][61];
            }
        } else if (m.specialFlag == Move.CASTLE_QUEENSIDE) {
            if (m.movedPieceId == WHITE_KING) {
                pieces[WHITE_ROOK] = applyMove(pieces[WHITE_ROOK], 0, 3);
                currentHash ^= zobristTable[WHITE_ROOK][0];
                currentHash ^= zobristTable[WHITE_ROOK][3];
            } else {
                pieces[BLACK_ROOK] = applyMove(pieces[BLACK_ROOK], 56, 59);
                currentHash ^= zobristTable[BLACK_ROOK][56];
                currentHash ^= zobristTable[BLACK_ROOK][59];
            }
        }

        this.lastMove = m;

        isWhiteTurn = !isWhiteTurn;
        currentHash ^= zobristBlackToMove;
        updateOccupancy();
    }

    public void unmakeMove(Move m) {
        int realTarget;

        if (m.promotionPieceId != 0) {
            pieces[m.promotionPieceId] ^= (1L << m.targetSquare);
            pieces[m.movedPieceId] |= (1L << m.startSquare);
        } else {
            pieces[m.movedPieceId] = applyMove(pieces[m.movedPieceId], m.targetSquare, m.startSquare);
        }

        if (m.specialFlag == Move.EN_PASSANT_CAPTURE) {
            if (m.targetSquare >= 40 && m.targetSquare <= 47) {
                realTarget = m.targetSquare - 8;
            } else {
                realTarget = m.targetSquare + 8;
            }
        } else {
            realTarget = m.targetSquare;
        }

        if (m.capturedPieceId != 0) {
            pieces[m.capturedPieceId] |= (1L << realTarget);
        }

        if (m.specialFlag == Move.CASTLE_KINGSIDE) {
            if (m.movedPieceId == WHITE_KING) {
                pieces[WHITE_ROOK] = applyMove(pieces[WHITE_ROOK], 5, 7);
            } else {
                pieces[BLACK_ROOK] = applyMove(pieces[BLACK_ROOK], 61, 63);
            }
        } else if (m.specialFlag == Move.CASTLE_QUEENSIDE) {
            if (m.movedPieceId == WHITE_KING) {
                pieces[WHITE_ROOK] = applyMove(pieces[WHITE_ROOK], 3, 0);
            } else {
                pieces[BLACK_ROOK] = applyMove(pieces[BLACK_ROOK], 59, 56);
            }
        }

        enPassantTarget = m.previousEnPassantTarget;
        castlingRights = m.previousCastlingRights;
        currentHash = m.previousHash;
        this.lastMove = m.previousLastMove;

        isWhiteTurn = !isWhiteTurn;
        updateOccupancy();
    }

    private int previousEnPassantForNullMove;
    private long previousHashForNullMove;

    public void makeNullMove() {
        previousEnPassantForNullMove = enPassantTarget;
        previousHashForNullMove = currentHash;

        if (enPassantTarget != -1) {
            currentHash ^= zobristEnPassantFile[enPassantTarget % 8];
        }
        enPassantTarget = -1;

        isWhiteTurn = !isWhiteTurn;
        currentHash ^= zobristBlackToMove;
        updateOccupancy();
    }

    public void unmakeNullMove() {
        enPassantTarget = previousEnPassantForNullMove;
        currentHash = previousHashForNullMove;
        isWhiteTurn = !isWhiteTurn;
        updateOccupancy();
    }

    private void addMovesForPiece(int pieceId, boolean isWhite, ArrayList<Move> moves) {
        long bitboard = pieces[pieceId];
        long targets = 0L;
        while (bitboard != 0) {
            int square = Long.numberOfTrailingZeros(bitboard);
            bitboard &= (bitboard - 1);

            switch (pieceId) {
                case WHITE_KNIGHT:
                case BLACK_KNIGHT:
                    targets = getValidKnightMove(square, isWhite);
                    break;
                case WHITE_BISHOP:
                case BLACK_BISHOP:
                    targets = getValidBishopMoves(square, isWhite);
                    break;
                case WHITE_ROOK:
                case BLACK_ROOK:
                    targets = getValidRookMoves(square, isWhite);
                    break;
                case WHITE_QUEEN:
                case BLACK_QUEEN:
                    targets = getValidQueenMoves(square, isWhite);
                    break;
                case WHITE_KING:
                case BLACK_KING:
                    targets = getValidKingMove(square, isWhite);
                    break;
            }

            while (targets != 0) {
                int targetSquare = Long.numberOfTrailingZeros(targets);
                targets &= (targets - 1);

                Move m = new Move(square, targetSquare, pieceId, 0, 0);
                m.capturedPieceId = getPieceAt(targetSquare);
                moves.add(m);
            }
        }
    }

    private void addPawnMoveOrPromotion(int square, int targetSquare, int pieceId, int specialFlag, ArrayList<Move> moves) {
        if ((targetSquare >= 56 && targetSquare <= 63) || (targetSquare >= 0 && targetSquare <= 7)) {
            if (pieceId == WHITE_PAWN) {
                Collections.addAll(moves,
                    new Move(square, targetSquare, pieceId, WHITE_KNIGHT, specialFlag),
                    new Move(square, targetSquare, pieceId, WHITE_BISHOP, specialFlag),
                    new Move(square, targetSquare, pieceId, WHITE_ROOK, specialFlag),
                    new Move(square, targetSquare, pieceId, WHITE_QUEEN, specialFlag)
                );
            } else {
                Collections.addAll(moves,
                    new Move(square, targetSquare, pieceId, BLACK_KNIGHT, specialFlag),
                    new Move(square, targetSquare, pieceId, BLACK_BISHOP, specialFlag),
                    new Move(square, targetSquare, pieceId, BLACK_ROOK, specialFlag),
                    new Move(square, targetSquare, pieceId, BLACK_QUEEN, specialFlag)
                );
            }
        } else {
            Move m = new Move(square, targetSquare, pieceId, 0, specialFlag);
            if (specialFlag == Move.EN_PASSANT_CAPTURE) {
                m.capturedPieceId = (pieceId == WHITE_PAWN) ? BLACK_PAWN : WHITE_PAWN; 
            } else {
                m.capturedPieceId = getPieceAt(targetSquare);
            }
            moves.add(m);
        }
    }

    private void addPawnMoves(boolean isWhite, ArrayList<Move> moves) {
        long pawns;
        int pieceId;
        if (isWhite) {
            pawns = pieces[WHITE_PAWN];
            pieceId = WHITE_PAWN;
        } else {
            pawns = pieces[BLACK_PAWN];
            pieceId = BLACK_PAWN;
        }

        while (pawns != 0) {
            int square = Long.numberOfTrailingZeros(pawns);
            pawns &= (pawns - 1);

            long singlePush = (isWhite ? (1L << square << 8) : (1L << square >>> 8)) & ~allCombined;
            int targetSquare = Long.numberOfTrailingZeros(singlePush);

            if (targetSquare != 64) {
                addPawnMoveOrPromotion(square, targetSquare, pieceId, 0, moves);
                
                if ((square >= 8 && square <= 15 && isWhite) || (square >= 48 && square <= 55 && !isWhite)) {
                    long doublePush = (isWhite ? (1L << targetSquare << 8) : (1L << targetSquare >>> 8)) & ~allCombined;
                    int doublePushTarget = Long.numberOfTrailingZeros(doublePush);
                    
                    if (doublePushTarget != 64) {
                        addPawnMoveOrPromotion(square, doublePushTarget, pieceId, Move.DOUBLE_PAWN_PUSH, moves);
                    }
                }
            }

            long captureLeft;
            long captureRight;
            if (isWhite) {
                captureLeft = (1L << square << 7) & blackCombined & NOT_H_FILE;
                captureRight = (1L << square << 9) & blackCombined & NOT_A_FILE;
            } else {
                captureLeft = (1L << square >>> 9) & whiteCombined & NOT_H_FILE;
                captureRight = (1L << square >>> 7) & whiteCombined & NOT_A_FILE;
            }

            int leftSquare = Long.numberOfTrailingZeros(captureLeft);
            if (leftSquare != 64) {
                addPawnMoveOrPromotion(square, leftSquare, pieceId, 0, moves);
            }

            int rightSquare = Long.numberOfTrailingZeros(captureRight);
            if (rightSquare != 64) {
                addPawnMoveOrPromotion(square, rightSquare, pieceId, 0, moves);
            }

            if (isWhite && enPassantTarget >= 40 && enPassantTarget <= 47) {
                if (square >= 32 && square <= 39) {
                    if ((square + 7 == enPassantTarget) || (square + 9 == enPassantTarget)) {
                        addPawnMoveOrPromotion(square, enPassantTarget, pieceId, Move.EN_PASSANT_CAPTURE, moves);
                    }
                }
            } else if (!isWhite && enPassantTarget >= 16 && enPassantTarget <= 23) {
                if (square >= 24 && square <= 31) {
                    if ((square - 9 == enPassantTarget) || (square - 7 == enPassantTarget)) {
                        addPawnMoveOrPromotion(square, enPassantTarget, pieceId, Move.EN_PASSANT_CAPTURE, moves);
                    }
                }
            }
        }
    }

    private void addCastlingRights(boolean isWhite, ArrayList<Move> moves) {
        if (isWhite) {
            if ((castlingRights & WHITE_KINGSIDE) != 0) {
                if (((1L << 5 | 1L << 6) & allCombined) == 0) {
                    if (!isSquareAttacked(4, !isWhite) && !isSquareAttacked(5, !isWhite) && !isSquareAttacked(6, !isWhite)) {
                        moves.add(new Move(4, 6, WHITE_KING, 0, Move.CASTLE_KINGSIDE));
                    }
                }
            }

            if ((castlingRights & WHITE_QUEENSIDE) != 0) {
                if (((1L << 1 | 1L << 2 | 1L << 3) & allCombined) == 0) {
                    if (!isSquareAttacked(2, !isWhite) && !isSquareAttacked(3, !isWhite) && !isSquareAttacked(4, !isWhite)) {
                        moves.add(new Move(4, 2, WHITE_KING, 0, Move.CASTLE_QUEENSIDE));
                    }
                }
            }

        } else {
            if ((castlingRights & BLACK_KINGSIDE) != 0) {
                if (((1L << 61 | 1L << 62) & allCombined) == 0) {
                    if (!isSquareAttacked(60, !isWhite) && !isSquareAttacked(61, !isWhite) && !isSquareAttacked(62, !isWhite)) {
                        moves.add(new Move(60, 62, BLACK_KING, 0, Move.CASTLE_KINGSIDE));
                    }
                }
            }

            if ((castlingRights & BLACK_QUEENSIDE) != 0) {
                if (((1L << 57 | 1L << 58 | 1L << 59) & allCombined) == 0) {
                    if (!isSquareAttacked(60, !isWhite) && !isSquareAttacked(59, !isWhite) && !isSquareAttacked(58, !isWhite)) {
                        moves.add(new Move(60, 58, BLACK_KING, 0, Move.CASTLE_QUEENSIDE));
                    }
                }
            }
        }
    }

    
    public ArrayList<Move> generateMoves(boolean isWhite) {
        generateBuffer.clear();

        addPawnMoves(isWhite, generateBuffer);

        addMovesForPiece(isWhite ? WHITE_KNIGHT : BLACK_KNIGHT, isWhite, generateBuffer);
        addMovesForPiece(isWhite ? WHITE_BISHOP : BLACK_BISHOP, isWhite, generateBuffer);
        addMovesForPiece(isWhite ? WHITE_ROOK : BLACK_ROOK, isWhite, generateBuffer);
        addMovesForPiece(isWhite ? WHITE_QUEEN : BLACK_QUEEN, isWhite, generateBuffer);
        addMovesForPiece(isWhite ? WHITE_KING : BLACK_KING, isWhite, generateBuffer);

        addCastlingRights(isWhite, generateBuffer);
        
        return generateBuffer;
    }

    public ArrayList<Move> generateCaptureMoves(boolean isWhite) {
        ArrayList<Move> moves = generateMoves(isWhite);
        ArrayList<Move> captureMoves = new ArrayList<>();

        for (Move m : moves) {
            if (m.capturedPieceId != 0) {
                captureMoves.add(m);
            }
        }

        return captureMoves;
    }

    private int findKingSquare(boolean isWhite) {
        if (isWhite) return Long.numberOfTrailingZeros(pieces[WHITE_KING]);
        return Long.numberOfTrailingZeros(pieces[BLACK_KING]);
    }

    public boolean isInCheck(boolean isWhite) {
        int square = findKingSquare(isWhite);
        return isSquareAttacked(square, !isWhite);
    }

    public ArrayList<Move> generateLegalMoves(boolean isWhite) {
        legalBuffer.clear();
        ArrayList<Move> moves = generateMoves(isWhite);

        for (Move m : moves) {
            makeMove(m);
            if (!isInCheck(isWhite)) {
                legalBuffer.add(m);
            }
            unmakeMove(m);
        }

        return legalBuffer;
    }

    public boolean isCheckmate(boolean isWhite) {
        ArrayList<Move> legalMoves = generateLegalMoves(isWhite);
        return legalMoves.isEmpty() && isInCheck(isWhite);
    }

    public boolean isStalemate(boolean isWhite) {
        ArrayList<Move> legalMoves = generateLegalMoves(isWhite);
        return legalMoves.isEmpty() && !isInCheck(isWhite);
    }


    public long perft(int depth, boolean isWhite) {
        long sum = 0;
        if (depth == 0) {
            return 1;
        } else if (depth > 0) {
            ArrayList<Move> moves = generateMoves(isWhite);
            for (Move m : moves) {
                makeMove(m);
                if (isInCheck(isWhite)) {
                    unmakeMove(m);
                    continue;
                }
                sum += perft(depth - 1, !isWhite);
                unmakeMove(m);
            }
            return sum;
        } else {
            return 0;
        }
    }











    public void loadFEN(String fen) {
        for (int i = 0; i < pieces.length; i++) {
            pieces[i] = 0L;
        }

        String[] fields = fen.split(" ");
        String[] ranks = fields[0].split("/");
        isWhiteTurn = fields[1].equals("w");

        for (int i = 0; i < ranks.length; i++) {
            int file = 0;
            for (int j = 0; j < ranks[i].length(); j++) {
                char character = ranks[i].charAt(j);
                int rank = 7 - i;
                long square = 1L << ((8 * rank) + file);

                if (!Character.isDigit(character)) {
                    switch (character) {
                        case 'r':
                            pieces[BLACK_ROOK] |= square;
                            break;
                        case 'n':
                            pieces[BLACK_KNIGHT] |= square;
                            break;
                        case 'b':
                            pieces[BLACK_BISHOP] |= square;
                            break;
                        case 'q':
                            pieces[BLACK_QUEEN] |= square;
                            break;
                        case 'k':
                            pieces[BLACK_KING] |= square;
                            break;
                        case 'p':
                            pieces[BLACK_PAWN] |= square;
                            break;
                        case 'R':
                            pieces[WHITE_ROOK] |= square;
                            break;
                        case 'N':
                            pieces[WHITE_KNIGHT] |= square;
                            break;
                        case 'B':
                            pieces[WHITE_BISHOP] |= square;
                            break;
                        case 'Q':
                            pieces[WHITE_QUEEN] |= square;
                            break;
                        case 'K':
                            pieces[WHITE_KING] |= square;
                            break;
                        case 'P':
                            pieces[WHITE_PAWN] |= square;
                            break;
                    }

                    file++;
                } else {
                    int num_empty = character - '0';
                    file += num_empty;
                }
            }
        }

        updateOccupancy();
    }

    public void printBoard() {
        for (int rank = 7; rank >= 0; rank--) {
            StringBuilder row = new StringBuilder();
            for (int file = 0; file < 8; file++) {
                int square = rank * 8 + file;
                long mask = 1L << square;
                char c = '·';
                for (int pieceId = 1; pieceId <= 12; pieceId++) {
                    if ((pieces[pieceId] & mask) != 0) {
                        c = PIECE_CHARS.charAt(pieceId);
                        break;
                    }
                }
                row.append(c).append(' ');
            }
            System.out.println((rank + 1) + " " + row);
        }
        System.out.println("  a b c d e f g h");
    }

}