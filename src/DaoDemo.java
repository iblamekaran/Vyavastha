import service.AllocationService;
import service.ReportService;

import java.time.LocalDate;

public class DaoDemo {
    public static void main(String[] args) {
        LocalDate date = LocalDate.of(2026, 12, 10);
        AllocationService.Result r = new AllocationService().allocateSession(date, "MORNING");
        System.out.println("Seated: " + r.allocations.size() + ", warnings: " + r.warnings);
        System.out.println(new ReportService().seatingChart(date, "MORNING"));
    }
}
