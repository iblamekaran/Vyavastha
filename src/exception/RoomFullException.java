package exception;

public class RoomFullException extends AllocationException {
    public RoomFullException(String message) {
        super(message);
    }
}
