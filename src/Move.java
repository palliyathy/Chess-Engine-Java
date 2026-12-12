public class Move {
    public static final int NORMAL = 0;
    public static final int DOUBLE_PAWN_PUSH = 1;
    public static final int EN_PASSANT_CAPTURE = 2;
    public static final int CASTLE_KINGSIDE = 3;
    public static final int CASTLE_QUEENSIDE = 4;

    public int startSquare;
    public int targetSquare;
    public int movedPieceId;
    public int capturedPieceId;
    public int promotionPieceId;
    public int specialFlag;
    public int previousEnPassantTarget;
    public int previousCastlingRights;
    public long previousHash;
    public Move previousLastMove;

    public Move(int startSquare, int targetSquare, int movedPieceId, int promotionPieceId, int specialFlag) {
        this.startSquare = startSquare;
        this.targetSquare = targetSquare;
        this.movedPieceId = movedPieceId;
        this.promotionPieceId = promotionPieceId;
        this.specialFlag = specialFlag;
        this.capturedPieceId = 0;
    }
}