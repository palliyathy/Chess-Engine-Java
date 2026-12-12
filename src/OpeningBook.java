import java.util.ArrayList;
import java.util.HashMap;

public class OpeningBook {
    public static final HashMap<Long, ArrayList<Move>> BOOK = new HashMap<>();

    static {
        // Ruy Lopez
        addBookMove(2719114354788446026L, new Move(12, 28, Board.WHITE_PAWN, 0, Move.DOUBLE_PAWN_PUSH));
        addBookMove(-9016570595978458059L, new Move(52, 36, Board.BLACK_PAWN, 0, Move.DOUBLE_PAWN_PUSH));
        addBookMove(-264912968828635686L, new Move(6, 21, Board.WHITE_KNIGHT, 0, 0));
        addBookMove(7718776903190060624L, new Move(57, 42, Board.BLACK_KNIGHT, 0,0));
        addBookMove(-5397705376487421961L, new Move(5, 33, Board.WHITE_BISHOP, 0, 0));
        addBookMove(-6194397436959010235L, new Move(62, 45, Board.BLACK_KNIGHT, 0, 0));
        addBookMove(3790674585008517326L, new Move(4, 6, Board.WHITE_KING, 0, Move.CASTLE_KINGSIDE));
        addBookMove(61565358460544479L, new Move(45, 28, Board.BLACK_KNIGHT, 0, 0));
        addBookMove(-264526498416688133L, new Move(5, 4, Board.WHITE_ROOK, 0, 0));
    }

    private static void addBookMove(long hash, Move move) {
        if (!BOOK.containsKey(hash)) {
            BOOK.put(hash, new ArrayList<>());
        }
        BOOK.get(hash).add(move);
    }

    public static ArrayList<Move> getBookMove(long hash) {
        return BOOK.get(hash);
    }
}
