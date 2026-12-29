import java.io.BufferedWriter;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;

public class AttendanceSystem {

    public static class Student {
        private final String usn;
        private String name;

        public Student(String usn, String name) {
            this.usn = usn.trim().toUpperCase();
            this.name = name.trim();
        }

        public String getUsn() {
            return usn;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            if (name != null && !name.isBlank()) {
                this.name = name.trim();
            }
        }

        @Override
        public String toString() {
            return usn + " - " + name;
        }
    }

    public static class Subject {
        private final String code;
        private String name;

        public Subject(String code, String name) {
            this.code = code.trim().toUpperCase();
            this.name = name.trim();
        }

        public String getCode() {
            return code;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            if (name != null && !name.isBlank()) {
                this.name = name.trim();
            }
        }

        @Override
        public String toString() {
            return code + " (" + name + ")";
        }
    }

    public static class AttendanceRecord {
        private final String usn;
        private final String subjectCode;
        private final LocalDate date;
        private final boolean present;

        public AttendanceRecord(String usn, String subjectCode, LocalDate date, boolean present) {
            this.usn = usn.trim().toUpperCase();
            this.subjectCode = subjectCode.trim().toUpperCase();
            this.date = date;
            this.present = present;
        }

        public String getUsn() {
            return usn;
        }

        public String getSubjectCode() {
            return subjectCode;
        }

        public LocalDate getDate() {
            return date;
        }

        public boolean isPresent() {
            return present;
        }

        public String toCsvRow(String studentName, String subjectName) {
            return String.join(",",
                    escapeCsv(date.toString()),
                    escapeCsv(subjectCode),
                    escapeCsv(subjectName),
                    escapeCsv(usn),
                    escapeCsv(studentName),
                    present ? "PRESENT" : "ABSENT"
            );
        }

        private String escapeCsv(String value) {
            if (value == null) return "";
            String escaped = value.replace("\"", "\"\"");
            return (escaped.contains(",") || escaped.contains("\"") || escaped.contains("\n"))
                    ? "\"" + escaped + "\""
                    : escaped;
        }
    }

    public static class AttendanceManager {
        private final Map<String, Student> students = new LinkedHashMap<>();
        private final Map<String, Subject> subjects = new LinkedHashMap<>();
        private final List<AttendanceRecord> records = new ArrayList<>();
        private final Set<String> uniqueKeys = new HashSet<>();

        public boolean addStudent(String usn, String name) {
            String key = usn.trim().toUpperCase();
            if (key.isEmpty() || name == null || name.isBlank() || students.containsKey(key)) {
                return false;
            }
            students.put(key, new Student(key, name));
            return true;
        }

        public boolean addSubject(String code, String name) {
            String key = code.trim().toUpperCase();
            if (key.isEmpty() || name == null || name.isBlank() || subjects.containsKey(key)) {
                return false;
            }
            subjects.put(key, new Subject(key, name));
            return true;
        }

        public boolean markAttendance(String usn, String subjectCode, LocalDate date, boolean present) {
            String normUsn = usn.trim().toUpperCase();
            String normSub = subjectCode.trim().toUpperCase();

            if (!students.containsKey(normUsn) || !subjects.containsKey(normSub) || date == null) {
                return false;
            }

            String entryKey = normSub + "|" + date + "|" + normUsn;
            if (uniqueKeys.contains(entryKey)) {
                return false;
            }

            uniqueKeys.add(entryKey);
            records.add(new AttendanceRecord(normUsn, normSub, date, present));
            return true;
        }

        public int getTotalClasses(String usn, String subjectCode) {
            String normUsn = usn.trim().toUpperCase();
            String normSub = subjectCode.trim().toUpperCase();
            int total = 0;
            for (AttendanceRecord r : records) {
                if (r.getUsn().equals(normUsn) && r.getSubjectCode().equals(normSub)) {
                    total++;
                }
            }
            return total;
        }

        public int getAttendedClasses(String usn, String subjectCode) {
            String normUsn = usn.trim().toUpperCase();
            String normSub = subjectCode.trim().toUpperCase();
            int attended = 0;
            for (AttendanceRecord r : records) {
                if (r.getUsn().equals(normUsn) && r.getSubjectCode().equals(normSub) && r.isPresent()) {
                    attended++;
                }
            }
            return attended;
        }

        public double getAttendancePercentage(String usn, String subjectCode) {
            int total = getTotalClasses(usn, subjectCode);
            if (total == 0) {
                return 0.0;
            }
            int attended = getAttendedClasses(usn, subjectCode);
            return (attended * 100.0) / total;
        }

        public Collection<Student> getAllStudents() {
            return students.values();
        }

        public Collection<Subject> getAllSubjects() {
            return subjects.values();
        }

        public List<AttendanceRecord> getAllRecords() {
            return Collections.unmodifiableList(records);
        }

        public Student getStudent(String usn) {
            return students.get(usn.trim().toUpperCase());
        }

        public Subject getSubject(String code) {
            return subjects.get(code.trim().toUpperCase());
        }
    }

    public static class CsvExporter {
        public static void exportSubjectSummary(AttendanceManager manager, String subjectCode, String filePath)
                throws IOException {
            Subject subject = manager.getSubject(subjectCode);
            if (subject == null) {
                throw new IllegalArgumentException("Subject not found: " + subjectCode);
            }

            try (PrintWriter out = new PrintWriter(new BufferedWriter(new FileWriter(filePath)))) {
                out.println("USN,Student Name,Subject Code,Subject Name,Attended,Total Classes,Percentage,Status (<75% Alert)");

                for (Student s : manager.getAllStudents()) {
                    int attended = manager.getAttendedClasses(s.getUsn(), subject.getCode());
                    int total = manager.getTotalClasses(s.getUsn(), subject.getCode());
                    double pct = manager.getAttendancePercentage(s.getUsn(), subject.getCode());
                    String alert = (total > 0 && pct < 75.0) ? "LOW ATTENDANCE" : "OK";

                    out.printf(Locale.US, "%s,%s,%s,%s,%d,%d,%.2f,%s%n",
                            csv(s.getUsn()),
                            csv(s.getName()),
                            csv(subject.getCode()),
                            csv(subject.getName()),
                            attended,
                            total,
                            pct,
                            csv(alert));
                }
            }
        }

        public static void exportAllLogs(AttendanceManager manager, String filePath) throws IOException {
            try (PrintWriter out = new PrintWriter(new BufferedWriter(new FileWriter(filePath)))) {
                out.println("Date,Subject Code,Subject Name,USN,Student Name,Status");

                for (AttendanceRecord r : manager.getAllRecords()) {
                    Student s = manager.getStudent(r.getUsn());
                    Subject sub = manager.getSubject(r.getSubjectCode());
                    String sName = (s != null) ? s.getName() : "";
                    String subName = (sub != null) ? sub.getName() : "";
                    out.println(r.toCsvRow(sName, subName));
                }
            }
        }

        private static String csv(String value) {
            if (value == null) return "";
            String escaped = value.replace("\"", "\"\"");
            return (escaped.contains(",") || escaped.contains("\"") || escaped.contains("\n"))
                    ? "\"" + escaped + "\""
                    : escaped;
        }
    }

    public static void main(String[] args) {
        AttendanceManager manager = new AttendanceManager();
        seedSampleData(manager);

        try (Scanner scanner = new Scanner(System.in)) {
            boolean running = true;
            while (running) {
                printMenu();
                String choice = scanner.nextLine().trim();

                switch (choice) {
                    case "1" -> {
                        System.out.print("Enter USN: ");
                        String usn = scanner.nextLine();
                        System.out.print("Enter Student Name: ");
                        String name = scanner.nextLine();
                        System.out.println(manager.addStudent(usn, name)
                                ? "Student added."
                                : "Could not add student (duplicate or blank input).");
                    }
                    case "2" -> {
                        System.out.print("Enter Subject Code: ");
                        String code = scanner.nextLine();
                        System.out.print("Enter Subject Name: ");
                        String name = scanner.nextLine();
                        System.out.println(manager.addSubject(code, name)
                                ? "Subject added."
                                : "Could not add subject (duplicate or blank input).");
                    }
                    case "3" -> markSessionAttendance(manager, scanner);
                    case "4" -> printSubjectReport(manager, scanner);
                    case "5" -> exportReports(manager, scanner);
                    case "6" -> running = false;
                    default -> System.out.println("Invalid option. Choose 1-6.");
                }
            }
        }
    }

    private static void printMenu() {
        System.out.println("\n=== Attendance Management System ===");
        System.out.println("1. Add Student");
        System.out.println("2. Add Subject");
        System.out.println("3. Mark Attendance for a Class Session");
        System.out.println("4. View Subject-Wise Attendance Report");
        System.out.println("5. Export Report / Logs to CSV");
        System.out.println("6. Exit");
        System.out.print("Select option: ");
    }

    private static void markSessionAttendance(AttendanceManager manager, Scanner scanner) {
        System.out.print("Enter Subject Code: ");
        String subCode = scanner.nextLine().trim().toUpperCase();
        if (manager.getSubject(subCode) == null) {
            System.out.println("Subject not found.");
            return;
        }

        System.out.print("Enter Date (YYYY-MM-DD): ");
        LocalDate date;
        try {
            date = LocalDate.parse(scanner.nextLine().trim());
        } catch (DateTimeParseException e) {
            System.out.println("Invalid date format. Use YYYY-MM-DD.");
            return;
        }

        int saved = 0;
        for (Student s : manager.getAllStudents()) {
            System.out.printf("Mark %s (%s) - P for Present, A for Absent: ", s.getUsn(), s.getName());
            String status = scanner.nextLine().trim().toUpperCase();
            boolean present = status.equals("P") || status.equals("PRESENT");
            if (!present && !status.equals("A") && !status.equals("ABSENT")) {
                System.out.println("Invalid input; marking Absent by default.");
                present = false;
            }
            if (manager.markAttendance(s.getUsn(), subCode, date, present)) {
                saved++;
            } else {
                System.out.println("Skipped duplicate entry for " + s.getUsn() + " on " + date);
            }
        }
        System.out.println("Saved " + saved + " attendance record(s).");
    }

    private static void printSubjectReport(AttendanceManager manager, Scanner scanner) {
        System.out.print("Enter Subject Code: ");
        String subCode = scanner.nextLine().trim().toUpperCase();
        Subject sub = manager.getSubject(subCode);
        if (sub == null) {
            System.out.println("Subject not found.");
            return;
        }

        System.out.println("\nReport for " + sub);
        System.out.printf("%-14s %-20s %-10s %-10s %-10s %-10s%n",
                "USN", "Name", "Attended", "Total", "Percent", "Alert");
        for (Student s : manager.getAllStudents()) {
            int attended = manager.getAttendedClasses(s.getUsn(), subCode);
            int total = manager.getTotalClasses(s.getUsn(), subCode);
            double pct = manager.getAttendancePercentage(s.getUsn(), subCode);
            String alert = (total > 0 && pct < 75.0) ? "LOW (<75%)" : "OK";
            System.out.printf("%-14s %-20s %-10d %-10d %-9.2f%% %-10s%n",
                    s.getUsn(), s.getName(), attended, total, pct, alert);
        }
    }

    private static void exportReports(AttendanceManager manager, Scanner scanner) {
        System.out.println("1. Export Subject Summary CSV");
        System.out.println("2. Export All Raw Attendance Logs CSV");
        System.out.print("Choose: ");
        String opt = scanner.nextLine().trim();

        try {
            if ("1".equals(opt)) {
                System.out.print("Enter Subject Code: ");
                String subCode = scanner.nextLine().trim().toUpperCase();
                String fileName = subCode + "_attendance_summary.csv";
                CsvExporter.exportSubjectSummary(manager, subCode, fileName);
                System.out.println("Exported to " + fileName);
            } else if ("2".equals(opt)) {
                String fileName = "all_attendance_logs.csv";
                CsvExporter.exportAllLogs(manager, fileName);
                System.out.println("Exported to " + fileName);
            } else {
                System.out.println("Invalid export choice.");
            }
        } catch (IOException | IllegalArgumentException e) {
            System.out.println("Export failed: " + e.getMessage());
        }
    }

    private static void seedSampleData(AttendanceManager manager) {
        manager.addSubject("BCS301", "Mathematics for Computer Science");
        manager.addSubject("BCS302", "Digital Design and Computer Organization");
        manager.addSubject("BCS303", "Operating Systems");
        manager.addSubject("BCS304", "Data Structures and Applications");

        
    }
}