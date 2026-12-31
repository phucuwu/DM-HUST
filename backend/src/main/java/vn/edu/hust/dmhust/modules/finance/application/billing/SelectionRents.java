package vn.edu.hust.dmhust.modules.finance.application.billing;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.finance.contract.Coverage.SourceProblem;

/** The month's rent of one admission's students, in key order, and the rooms they pay for. */
record SelectionRents(List<Rent> students, Set<UUID> billedRooms) {

  /** A student's rent for the month, or why its sources cannot give it. */
  record Rent(UUID student, ReadMonthlyRentHandler.Detail detail, Set<SourceProblem> problems) {}

  SelectionRents {
    students = List.copyOf(students);
    billedRooms = Set.copyOf(billedRooms);
  }

  // TRACE: US-S2-F15-004 AC-S2-F15-004-04 BR-RT-04 BR-RT-09 BR-RT-14
  /** One student's source problem stays that student's own. */
  static SelectionRents read(ReadMonthlyRentHandler rent, Set<UUID> students, YearMonth month) {
    var rents = rent.forStudents(students, month);
    var result = new ArrayList<Rent>();
    var rooms = new HashSet<UUID>();
    for (var student : students.stream().sorted(ManageMonthlyChargeAdmissionHandler.ORDER).toList())
      try {
        var detail = rents.detail(student);
        result.add(new Rent(student, detail, Set.of()));
        for (var line : detail.lines()) rooms.add(line.rate().roomId());
      } catch (ReadMonthlyRentHandler.SourceUnavailable unavailable) {
        result.add(new Rent(student, null, unavailable.problems()));
      }
    return new SelectionRents(result, rooms);
  }
}
