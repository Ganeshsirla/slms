package com.slms.config;

import com.slms.domain.entity.*;
import com.slms.domain.enums.*;
import com.slms.repository.*;
import com.slms.service.RiskService;
import com.slms.service.SettingsService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Seeds a demonstration library the first time the app starts on an empty
 * database. Loan dates are relative to "today", so the 12-month chart and the
 * recommender always have meaningful data during the viva.
 *
 * <p>Run with the dev (MySQL) or h2 profile. Everything is deterministic
 * (Random(42)) so screenshots and demo numbers stay stable.
 */
@Component
@Profile({"dev", "h2"})
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true", matchIfMissing = true)
public class DataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);
    private static final String DEMO_PASSWORD = "password123";
    private static final Random RANDOM = new Random(42);

    private final UserRepository userRepository;
    private final MemberProfileRepository memberRepository;
    private final CategoryRepository categoryRepository;
    private final BookRepository bookRepository;
    private final BookCopyRepository copyRepository;
    private final LoanRepository loanRepository;
    private final ReservationRepository reservationRepository;
    private final FineRepository fineRepository;
    private final ReviewRepository reviewRepository;
    private final NotificationRepository notificationRepository;
    private final AuditLogRepository auditLogRepository;
    private final SystemSettingRepository settingRepository;
    private final PasswordEncoder passwordEncoder;
    private final SettingsService settingsService;
    private final RiskService riskService;

    public DataSeeder(UserRepository userRepository, MemberProfileRepository memberRepository,
                      CategoryRepository categoryRepository, BookRepository bookRepository,
                      BookCopyRepository copyRepository, LoanRepository loanRepository,
                      ReservationRepository reservationRepository, FineRepository fineRepository,
                      ReviewRepository reviewRepository, NotificationRepository notificationRepository,
                      AuditLogRepository auditLogRepository, SystemSettingRepository settingRepository,
                      PasswordEncoder passwordEncoder, SettingsService settingsService,
                      RiskService riskService) {
        this.userRepository = userRepository;
        this.memberRepository = memberRepository;
        this.categoryRepository = categoryRepository;
        this.bookRepository = bookRepository;
        this.copyRepository = copyRepository;
        this.loanRepository = loanRepository;
        this.reservationRepository = reservationRepository;
        this.fineRepository = fineRepository;
        this.reviewRepository = reviewRepository;
        this.notificationRepository = notificationRepository;
        this.auditLogRepository = auditLogRepository;
        this.settingRepository = settingRepository;
        this.passwordEncoder = passwordEncoder;
        this.settingsService = settingsService;
        this.riskService = riskService;
    }

    private static final String[][] STUDENTS = {
            // name, roll, department, year, tier
            {"Aarav Mehta", "2023CSE001", "Computer Science", "2", "UG"},
            {"Diya Sharma", "2023CSE014", "Computer Science", "2", "UG"},
            {"Rohan Iyer", "2023CSE027", "Computer Science", "2", "UG"},
            {"Ananya Rao", "2022ECE003", "Electronics", "3", "UG"},
            {"Kabir Singh", "2023MEC011", "Mechanical", "2", "UG"},
            {"Isha Verma", "2024CSE005", "Computer Science", "1", "UG"},
            {"Arjun Nair", "2024CSE021", "Computer Science", "1", "UG"},
            {"Meera Joshi", "2022CSE009", "Computer Science", "3", "UG"},
            {"Vivaan Patel", "2023EEE007", "Electrical", "2", "UG"},
            {"Saanvi Gupta", "2024CSE033", "Computer Science", "1", "UG"},
            {"Aditya Kulkarni", "2021CSE004", "Computer Science", "4", "UG"},
            {"Tara Menon", "2024ECE012", "Electronics", "1", "UG"},
            {"Dev Malhotra", "2023MEC019", "Mechanical", "2", "UG"},
            {"Nisha Pillai", "2022CSE031", "Computer Science", "3", "UG"},
            {"Yash Chauhan", "2024CIV002", "Civil", "1", "UG"},
            {"Priya Deshmukh", "2025CSE101", "Computer Science", "1", "PG"},
            {"Nikhil Bhat", "2025CSE105", "Computer Science", "1", "PG"},
            {"Sneha Reddy", "2025ECE108", "Electronics", "1", "PG"},
            {"Dr. Ramesh Subramanian", "FAC-CSE-01", "Computer Science", null, "FACULTY"},
            {"Dr. Kavita Bose", "FAC-CSE-02", "Computer Science", null, "FACULTY"}
    };

    private static final String[][] BOOKS = {
            {"Operating Systems: Three Easy Pieces", "Remzi Arpaci-Dusseau, Andrea Arpaci-Dusseau", "Computer Science", "2018", "680", "operating systems, os, kernel, beginners, easy", "A friendly introduction to operating systems: processes, memory and persistence, explained with small experiments."},
            {"Modern Operating Systems", "Andrew S. Tanenbaum", "Computer Science", "2015", "1150", "operating systems, os, design, systems", "A survey of operating system design from process scheduling to distributed systems."},
            {"Computer Networks", "Andrew S. Tanenbaum, David Wetherall", "Computer Science", "2012", "950", "networking, protocols, tcp, internet", "Network layers, protocols and the engineering trade-offs behind the internet."},
            {"Database System Concepts", "Abraham Silberschatz", "Computer Science", "2019", "1376", "database, dbms, sql, relational", "Foundations of relational databases, transactions and storage."},
            {"Introduction to Algorithms", "Thomas H. Cormen, Charles Leiserson", "Computer Science", "2022", "1312", "algorithms, data structures, complexity", "The standard reference for algorithm analysis and design."},
            {"Learning SQL", "Alan Beaulieu", "Computer Science", "2020", "360", "sql, database, beginners, easy, queries", "A hands-on, beginner-friendly guide to writing SQL queries."},
            {"Clean Code", "Robert C. Martin", "Computer Science", "2008", "464", "programming, software, best practices, code", "Practical advice on writing readable, maintainable code."},
            {"The Pragmatic Programmer", "Andrew Hunt, David Thomas", "Computer Science", "2019", "352", "programming, software, career", "Timeless habits for professional software development."},
            {"Artificial Intelligence: A Modern Approach", "Stuart Russell, Peter Norvig", "Computer Science", "2020", "1136", "ai, artificial intelligence, search, planning", "The broad textbook on intelligent agents, search, learning and reasoning."},
            {"Deep Learning", "Ian Goodfellow, Yoshua Bengio", "Computer Science", "2016", "775", "ai, machine learning, neural networks", "Mathematical foundations of deep neural networks."},
            {"Structure and Interpretation of Computer Programs", "Harold Abelson, Gerald Sussman", "Computer Science", "1996", "657", "programming, lisp, abstraction", "A classic introduction to computational thinking using Scheme."},
            {"Design Patterns", "Erich Gamma, Richard Helm", "Computer Science", "1994", "395", "software, patterns, oop, design", "The gang-of-four catalogue of reusable object-oriented designs."},
            {"Compilers: Principles, Techniques and Tools", "Alfred Aho, Monica Lam", "Computer Science", "2006", "1000", "compilers, languages, parsing", "From lexical analysis to optimisation, the dragon book."},
            {"You Don't Know JS Yet", "Kyle Simpson", "Computer Science", "2020", "280", "javascript, programming, web, beginners", "A clear look at how JavaScript really works, scope to closures."},
            {"Python Crash Course", "Eric Matthes", "Computer Science", "2019", "544", "python, programming, beginners, easy", "A project-based introduction to Python for absolute beginners."},
            {"Computer Organization and Architecture", "William Stallings", "Computer Science", "2016", "864", "architecture, hardware, cpu", "How processors, memory hierarchies and I/O fit together."},
            {"Cryptography and Network Security", "William Stallings", "Computer Science", "2017", "776", "security, cryptography, networking", "Encryption, authentication and network security principles."},
            {"Discrete Mathematics and Its Applications", "Kenneth Rosen", "Mathematics", "2018", "944", "mathematics, discrete, logic, sets", "Logic, sets, graphs and counting for computer science."},
            {"Linear Algebra Done Right", "Sheldon Axler", "Mathematics", "2015", "340", "mathematics, algebra, vectors, proof", "A proof-oriented treatment of vector spaces and linear maps."},
            {"Calculus: Early Transcendentals", "James Stewart", "Mathematics", "2015", "1368", "mathematics, calculus, limits", "The standard calculus text with worked examples."},
            {"Concrete Mathematics", "Ronald Graham, Donald Knuth", "Mathematics", "1994", "657", "mathematics, discrete, sums, recurrence", "A foundation for computer science mathematics."},
            {"Introduction to Probability", "Dimitri Bertsekas, John Tsitsiklis", "Mathematics", "2008", "528", "probability, statistics, mathematics", "Probability for engineering and applied science."},
            {"Numerical Methods for Engineers", "Steven Chapra, Raymond Canale", "Mathematics", "2014", "992", "numerical, mathematics, engineering", "Numerical techniques with engineering applications."},
            {"Graph Theory", "Reinhard Diestel", "Mathematics", "2017", "448", "graph theory, mathematics, networks", "A rigorous introduction to modern graph theory."},
            {"Statistics for Engineers and Scientists", "William Navidi", "Mathematics", "2019", "928", "statistics, probability, data", "Applied statistics with real data sets and interpretation."},
            {"University Physics", "Hugh Young, Roger Freedman", "Physics", "2019", "1600", "physics, mechanics, beginners", "A complete first course in physics with problems."},
            {"Introduction to Quantum Mechanics", "David Griffiths", "Physics", "2018", "512", "quantum, physics, mechanics", "A clear, example-driven introduction to quantum mechanics."},
            {"Classical Mechanics", "Herbert Goldstein", "Physics", "2001", "638", "mechanics, physics, lagrangian", "Graduate-level classical mechanics."},
            {"A Brief History of Time", "Stephen Hawking", "Physics", "1988", "212", "physics, cosmology, popular science, easy", "Black holes, the big bang and time, written for everyone."},
            {"The Feynman Lectures on Physics", "Richard Feynman", "Physics", "2011", "1552", "physics, lectures, mechanics", "Feynman's celebrated introductory physics lectures."},
            {"Introduction to Electrodynamics", "David Griffiths", "Physics", "2017", "624", "physics, electrodynamics, fields", "Electrostatics to radiation with a conversational style."},
            {"Thermodynamics: An Engineering Approach", "Yunus Cengel, Michael Boles", "Physics", "2018", "1008", "thermodynamics, physics, engineering", "Energy, entropy and thermodynamic cycles for engineers."},
            {"Fundamentals of Electric Circuits", "Charles Alexander, Matthew Sadiku", "Electrical Engineering", "2016", "992", "circuits, electrical, beginners", "Circuit analysis from Ohm's law to phasors."},
            {"Microelectronic Circuits", "Adel Sedra, Kenneth Smith", "Electrical Engineering", "2019", "1360", "electronics, circuits, amplifiers", "Devices and amplifier design for electronics courses."},
            {"Signals and Systems", "Alan Oppenheim, Alan Willsky", "Electrical Engineering", "1996", "957", "signals, systems, fourier", "Continuous and discrete signal analysis."},
            {"Power System Analysis", "Hadi Saadat", "Electrical Engineering", "2010", "768", "power, electrical, grids", "Load flow, fault analysis and stability."},
            {"Digital Design", "M. Morris Mano, Michael Ciletti", "Electrical Engineering", "2012", "576", "digital, logic, hardware", "Boolean logic, combinational and sequential design."},
            {"Control Systems Engineering", "Norman Nise", "Electrical Engineering", "2019", "800", "control, systems, engineering", "Feedback control with practical design examples."},
            {"Principles of Management", "P. C. Tripathi, P. N. Reddy", "Management", "2017", "420", "management, business, beginners", "Planning, organising and leading in organisations."},
            {"Organizational Behaviour", "Stephen Robbins, Timothy Judge", "Management", "2018", "768", "management, behaviour, teams", "Individual and group behaviour at work."},
            {"Marketing Management", "Philip Kotler, Kevin Keller", "Management", "2015", "832", "marketing, business, strategy", "Segmentation, branding and marketing strategy."},
            {"Financial Management", "I. M. Pandey", "Management", "2015", "760", "finance, management, accounting", "Capital budgeting, cost of capital and working capital."},
            {"Human Resource Management", "Gary Dessler", "Management", "2019", "672", "hr, management, people", "Recruitment, performance and compensation practice."},
            {"Operations Management", "William Stevenson", "Management", "2018", "912", "operations, management, supply chain", "Process design, quality and inventory management."},
            {"Things Fall Apart", "Chinua Achebe", "Literature", "1958", "209", "fiction, novel, africa, classic", "The story of Okonkwo and a community under change."},
            {"To Kill a Mockingbird", "Harper Lee", "Literature", "1960", "281", "fiction, novel, classic, justice", "Childhood, prejudice and conscience in the American South."},
            {"The God of Small Things", "Arundhati Roy", "Literature", "1997", "340", "fiction, novel, india, family", "A family story of love and the laws that break it."},
            {"1984", "George Orwell", "Literature", "1949", "328", "fiction, dystopia, classic, politics", "Surveillance, language and power in a totalitarian state."},
            {"Sapiens: A Brief History of Humankind", "Yuval Noah Harari", "History", "2011", "498", "history, civilisation, popular science", "How Homo sapiens came to shape the planet."},
            {"The Discovery of India", "Jawaharlal Nehru", "History", "1946", "584", "history, india, culture", "A reflection on Indian history and identity."}
    };

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.count() > 0) {
            log.info("Seed data already present ({} users); skipping.", userRepository.count());
            return;
        }
        log.info("Seeding Smart Library demo data...");
        seedSettings();
        Map<String, Category> categories = seedCategories();
        User admin = seedUser("Library Administrator", "admin@slms.local", Role.ADMIN, UserStatus.ACTIVE);
        User librarian = seedUser("Meera Nair", "librarian@slms.local", Role.LIBRARIAN, UserStatus.ACTIVE);

        List<MemberProfile> members = seedMembers();
        List<MemberProfile> borrowable = members.stream()
                .filter(m -> m.getUser().getStatus() == UserStatus.ACTIVE && !m.isBlocked())
                .toList();

        List<Book> books = seedBooks(categories);
        Map<Long, List<BookCopy>> copiesByBook = seedCopies(books);
        LocalDateTime now = LocalDateTime.now();

        Set<Long> activeCopyIds = new HashSet<>();
        List<Loan> activeLoans = seedActiveLoans(books, copiesByBook, borrowable, activeCopyIds, now, librarian);
        Map<Long, LocalDateTime> lastReturned = seedHistory(books, copiesByBook, borrowable, activeCopyIds, now);
        seedReservations(books, copiesByBook, members, activeCopyIds.size());
        seedReviews(borrowable);
        seedNotifications(activeLoans, members);

        Notification seedNotice = new Notification(admin, NotificationType.NUDGE,
                "Demo data loaded: " + books.size() + " titles, " + members.size() + " members and 12 months of loans.");
        notificationRepository.save(seedNotice);
        AuditLog entry = new AuditLog();
        entry.setAction("SYSTEM_SEED");
        entry.setEntity("Database");
        entry.setEntityId("seed");
        entry.setAfterJson("{\"books\":" + books.size() + ",\"members\":" + members.size() + "}");
        auditLogRepository.save(entry);

        settingsService.refresh();
        log.info("Seed complete: {} books, {} copies, {} loans, {} reviews, {} fines.",
                books.size(), copyRepository.count(), loanRepository.count(),
                reviewRepository.count(), fineRepository.count());
    }

    private void seedSettings() {
        String[][] defaults = {
                {"loan.limit.UG", "3", "Maximum concurrent loans for undergraduate members"},
                {"loan.limit.PG", "5", "Maximum concurrent loans for postgraduate members"},
                {"loan.limit.FACULTY", "10", "Maximum concurrent loans for faculty members"},
                {"loan.days.UG", "14", "Loan period in days for undergraduate members"},
                {"loan.days.PG", "21", "Loan period in days for postgraduate members"},
                {"loan.days.FACULTY", "30", "Loan period in days for faculty members"},
                {"loan.maxRenewals", "2", "Renewals allowed per loan"},
                {"fine.perDay", "5.00", "Fine charged per overdue day"},
                {"fine.graceDays", "2", "Overdue days ignored before a fine starts"},
                {"fine.blockThreshold", "100.00", "Unpaid fines above which borrowing is blocked"},
                {"reservation.holdHours", "24", "Hours a returned copy is held for the next in queue"},
                {"risk.highThreshold", "0.66", "Probability at or above which a loan is HIGH risk"},
                {"risk.mediumThreshold", "0.33", "Probability at or above which a loan is MEDIUM risk"}
        };
        for (String[] row : defaults) {
            if (settingRepository.findByKey(row[0]).isEmpty()) {
                settingRepository.save(new SystemSetting(row[0], row[1], row[2]));
            }
        }
    }

    private Map<String, Category> seedCategories() {
        Map<String, Category> categories = new LinkedHashMap<>();
        for (String name : new String[]{"Computer Science", "Mathematics", "Physics",
                "Electrical Engineering", "Management", "Literature", "History"}) {
            Category category = categoryRepository.findByNameIgnoreCase(name)
                    .orElseGet(() -> categoryRepository.save(new Category(name)));
            categories.put(name, category);
        }
        return categories;
    }

    private User seedUser(String name, String email, Role role, UserStatus status) {
        User user = new User(name, email, passwordEncoder.encode(DEMO_PASSWORD), role, status);
        return userRepository.save(user);
    }

    private List<MemberProfile> seedMembers() {
        List<MemberProfile> members = new ArrayList<>();
        for (int i = 0; i < STUDENTS.length; i++) {
            String[] row = STUDENTS[i];
            String email = row[0].toLowerCase(Locale.ROOT).replaceAll("[^a-z]+", ".")
                    .replaceAll("^\\.|\\.$", "") + "@student.slms.local";
            // Two students deliberately wait for approval; everyone else is active.
            UserStatus status = (i == 12 || i == 13) ? UserStatus.PENDING : UserStatus.ACTIVE;
            User user = seedUser(row[0], email, Role.STUDENT, status);
            MemberProfile member = new MemberProfile();
            member.setUser(user);
            member.setRollNumber(row[1]);
            member.setDepartment(row[2]);
            member.setStudyYear(row[3] == null ? null : Integer.valueOf(row[3]));
            member.setTier(MembershipTier.valueOf(row[4]));
            boolean expiredDemo = "FAC-CSE-02".equals(row[1]);
            member.setMembershipExpiry(expiredDemo ? LocalDate.now().minusDays(12) : LocalDate.now().plusYears(1));
            member.setBlocked(false);
            member.setLateReturns(0);
            member.setCreatedAt(LocalDateTime.now().minusMonths(10));
            members.add(memberRepository.save(member));
        }
        return members;
    }

    private List<Book> seedBooks(Map<String, Category> categories) {
        List<Book> books = new ArrayList<>();
        int index = 0;
        for (String[] row : BOOKS) {
            Book book = new Book();
            book.setTitle(row[0]);
            book.setAuthors(row[1]);
            book.setCategory(categories.get(row[2]));
            book.setPublishYear(Integer.parseInt(row[3]));
            book.setPages(Integer.parseInt(row[4]));
            book.setTags(row[5]);
            book.setDescription(row[6]);
            book.setIsbn13(isbnFor(index++));
            book.setLanguage("English");
            book.setPublisher(row[2].equals("Literature") || row[2].equals("History")
                    ? "Penguin Classics" : "Pearson Education");
            book.setCreatedAt(LocalDateTime.now().minusMonths(11));
            books.add(bookRepository.save(book));
        }
        return books;
    }

    /** 13-digit, 978-prefixed, unique pseudo ISBNs for the demo catalogue. */
    private String isbnFor(int index) {
        return "978" + String.format("%010d", 1000000000L + index);
    }

    private Map<Long, List<BookCopy>> seedCopies(List<Book> books) {
        Map<Long, List<BookCopy>> copiesByBook = new LinkedHashMap<>();
        int accession = 1000;
        for (int i = 0; i < books.size(); i++) {
            Book book = books.get(i);
            // Force two titles to be fully checked out so the reservation demo works.
            int count = i == 0 ? 2 : i == 5 ? 1 : 2 + (i % 3);
            List<BookCopy> copies = new ArrayList<>();
            for (int c = 0; c < count; c++) {
                BookCopy copy = new BookCopy();
                copy.setAccessionNo(String.format("SLMS-%04d", accession++));
                copy.setBook(book);
                copy.setShelf(String.format("%s-%c%02d",
                        book.getCategory().getName().substring(0, 2).toUpperCase(),
                        (char) ('A' + (i % 6)), (c + 1) * 3));
                copy.setCondition(c == 0 && i % 11 == 0 ? "FAIR" : "GOOD");
                copy.setStatus(BookStatus.AVAILABLE);
                copies.add(copyRepository.save(copy));
            }
            copiesByBook.put(book.getId(), copies);
        }
        return copiesByBook;
    }

    private List<Loan> seedActiveLoans(List<Book> books, Map<Long, List<BookCopy>> copiesByBook,
                                       List<MemberProfile> members, Set<Long> activeCopyIds,
                                       LocalDateTime now, User librarian) {
        List<Loan> active = new ArrayList<>();
        int memberIndex = 0;
        // Titles 0 and 5: every copy is on loan -> waitlist demo.
        for (int bookIndex : new int[]{0, 5}) {
            for (BookCopy copy : copiesByBook.get(books.get(bookIndex).getId())) {
                MemberProfile member = members.get(memberIndex++ % members.size());
                active.add(saveActiveLoan(copy, member, librarian, now.minusDays(6 + RANDOM.nextInt(10)),
                        activeCopyIds));
            }
        }
        for (int i = 0; i < 9; i++) {
            MemberProfile member = members.get((memberIndex++ % Math.max(members.size() - 2, 1)));
            Book book = books.get(10 + (i * 4) % 38);
            BookCopy copy = copiesByBook.get(book.getId()).stream()
                    .filter(c -> !activeCopyIds.contains(c.getId()))
                    .findFirst().orElse(null);
            if (copy == null) {
                continue;
            }
            int issuedDaysAgo = i % 4 == 0 ? 30 + i : i % 3 == 0 ? 0 : 5 + RANDOM.nextInt(8);
            active.add(saveActiveLoan(copy, member, librarian, now.minusDays(issuedDaysAgo), activeCopyIds));
        }
        return active;
    }

    private Loan saveActiveLoan(BookCopy copy, MemberProfile member, User librarian,
                                LocalDateTime issuedAt, Set<Long> activeCopyIds) {
        copy.setStatus(BookStatus.ON_LOAN);
        copyRepository.save(copy);
        activeCopyIds.add(copy.getId());

        int days = member.getTier().defaultLoanDays();
        Loan loan = new Loan();
        loan.setCopy(copy);
        loan.setBook(copy.getBook());
        loan.setMember(member);
        loan.setIssuedBy(librarian);
        loan.setIssuedAt(issuedAt);
        loan.setDueAt(issuedAt.plusDays(days));
        loan.setRenewCount(0);
        loan.setStatus(loan.getDueAt().isBefore(LocalDateTime.now()) ? LoanStatus.OVERDUE : LoanStatus.ACTIVE);
        Loan saved = loanRepository.save(loan);
        RiskService.RiskAssessment risk = riskService.assess(saved);
        saved.setRiskScore(risk.probability());
        saved.setRiskBand(risk.band());
        return loanRepository.save(saved);
    }

    private Map<Long, LocalDateTime> seedHistory(List<Book> books, Map<Long, List<BookCopy>> copiesByBook,
                                                 List<MemberProfile> members, Set<Long> activeCopyIds,
                                                 LocalDateTime now) {
        Map<Long, LocalDateTime> lastReturned = new HashMap<>();
        Map<String, Boolean> reviewedPairs = new HashMap<>();
        int created = 0;
        int attempts = 0;
        while (created < 110 && attempts < 600) {
            attempts++;
            MemberProfile member = members.get(RANDOM.nextInt(members.size()));
            int daysAgo = 6 + RANDOM.nextInt(344);
            // Computer Science demand grew over the year: recent months lean heavily
            // towards those titles, which gives the forecast a real trend to find.
            Book book = (daysAgo <= 95 && RANDOM.nextInt(100) < 55)
                    ? books.get(RANDOM.nextInt(17))
                    : books.get(RANDOM.nextInt(books.size()));
            LocalDateTime issuedAt = now.minusDays(daysAgo).withHour(9 + RANDOM.nextInt(8))
                    .withMinute(RANDOM.nextInt(60)).withSecond(0).withNano(0);
            BookCopy copy = copiesByBook.get(book.getId()).stream()
                    .filter(c -> !activeCopyIds.contains(c.getId()))
                    .filter(c -> {
                        LocalDateTime last = lastReturned.get(c.getId());
                        return last == null || last.isBefore(issuedAt.minusHours(2));
                    })
                    .findFirst().orElse(null);
            if (copy == null) {
                continue;
            }
            int days = member.getTier().defaultLoanDays();
            LocalDateTime dueAt = issuedAt.plusDays(days);
            // Most books come back on time; roughly one in six is a few days late,
            // which keeps the risk model and the fine ledger realistic.
            LocalDateTime returnedAt = issuedAt.plusDays(2 + RANDOM.nextInt(days + 3));
            if (returnedAt.isAfter(now)) {
                returnedAt = now.minusHours(1);
            }
            if (returnedAt.isBefore(issuedAt.plusHours(6))) {
                continue;
            }
            lastReturned.put(copy.getId(), returnedAt);

            Loan loan = new Loan();
            loan.setCopy(copy);
            loan.setBook(book);
            loan.setMember(member);
            loan.setIssuedAt(issuedAt);
            loan.setDueAt(dueAt);
            loan.setReturnedAt(returnedAt);
            loan.setRenewCount(RANDOM.nextInt(3) == 0 ? 1 : 0);
            loan.setStatus(LoanStatus.RETURNED);
            loan.setCreatedAt(issuedAt);
            RiskService.RiskAssessment risk = riskService.assess(loan);
            loan.setRiskScore(risk.probability());
            loan.setRiskBand(risk.band());
            Loan saved = loanRepository.save(loan);
            created++;

            long lateDays = Math.max(0, ChronoUnit.DAYS.between(dueAt.toLocalDate(),
                    returnedAt.toLocalDate()));
            if (lateDays > 0) {
                member.setLateReturns(member.getLateReturns() + 1);
                memberRepository.save(member);
                long chargeable = lateDays - 2;
                if (chargeable > 0) {
                    Fine fine = new Fine();
                    fine.setLoan(saved);
                    fine.setMember(member);
                    fine.setAmount(new BigDecimal(5).multiply(BigDecimal.valueOf(chargeable)));
                    fine.setReason("Overdue by " + lateDays + " day(s)");
                    fine.setStatus(RANDOM.nextInt(10) < 6 ? FineStatus.PAID : FineStatus.UNPAID);
                    fine.setCreatedAt(returnedAt);
                    if (fine.getStatus() == FineStatus.PAID) {
                        fine.setSettledAt(returnedAt.plusDays(2));
                        fine.setWaiverNote("Cash");
                    }
                    fineRepository.save(fine);
                }
            }

            String pair = member.getId() + ":" + book.getId();
            if (!reviewedPairs.containsKey(pair) && RANDOM.nextInt(10) < 6) {
                reviewedPairs.put(pair, true);
                Review review = new Review();
                review.setBook(book);
                review.setMember(member);
                review.setRating(3 + RANDOM.nextInt(3));
                review.setComment(reviewComment(book.getTitle()));
                review.setCreatedAt(returnedAt.plusDays(3));
                reviewRepository.save(review);
            }
        }

        // One waived fine so the librarian console shows all three states.
        List<Fine> fines = fineRepository.findAll();
        if (!fines.isEmpty()) {
            Fine waived = fines.get(fines.size() - 1);
            waived.setStatus(FineStatus.WAIVED);
            waived.setWaiverNote("Student reported a family emergency; waived by the librarian.");
            waived.setSettledAt(LocalDateTime.now().minusDays(4));
            fineRepository.save(waived);
        }
        return lastReturned;
    }

    private void seedReservations(List<Book> books, Map<Long, List<BookCopy>> copiesByBook,
                                  List<MemberProfile> members, int activeLoanCount) {
        List<MemberProfile> eligible = members.stream()
                .filter(m -> m.getUser().getStatus() == UserStatus.ACTIVE && !m.isBlocked())
                .toList();
        int cursor = eligible.size() - 1;
        LocalDateTime now = LocalDateTime.now();
        for (int bookIndex : new int[]{0, 5}) {
            Book book = books.get(bookIndex);
            for (int position = 1; position <= 2; position++) {
                MemberProfile member = eligible.get(Math.abs(cursor--) % eligible.size());
                Reservation reservation = new Reservation();
                reservation.setBook(book);
                reservation.setMember(member);
                reservation.setRequestedAt(now.minusDays(3 - position).minusHours(position));
                reservation.setQueuePosition(position);
                reservation.setStatus(ReservationStatus.PENDING);
                reservationRepository.save(reservation);
            }
        }
    }

    private void seedReviews(List<MemberProfile> members) {
        for (Book book : bookRepository.findAll()) {
            double average = reviewRepository.averageRating(book.getId());
            long count = reviewRepository.countByBook_Id(book.getId());
            book.setAvgRating(average);
            book.setRatingCount((int) count);
            bookRepository.save(book);
        }
    }

    private void seedNotifications(List<Loan> activeLoans, List<MemberProfile> members) {
        for (Loan loan : activeLoans) {
            Notification notification = new Notification(loan.getMember().getUser(),
                    loan.getStatus() == LoanStatus.OVERDUE ? NotificationType.OVERDUE : NotificationType.LOAN_ISSUED,
                    loan.getStatus() == LoanStatus.OVERDUE
                            ? "\"" + loan.getBook().getTitle() + "\" was due on " + loan.getDueAt().toLocalDate()
                            + ". Please return it."
                            : "\"" + loan.getBook().getTitle() + "\" is due on " + loan.getDueAt().toLocalDate() + ".");
            notification.setCreatedAt(loan.getIssuedAt().plusHours(1));
            notificationRepository.save(notification);
        }
        MemberProfile first = members.get(0);
        Notification welcome = new Notification(first.getUser(), NotificationType.ACCOUNT_APPROVED,
                "Welcome to the Smart Library. Your membership is active until "
                        + first.getMembershipExpiry() + ".");
        welcome.setCreatedAt(LocalDateTime.now().minusMonths(9));
        notificationRepository.save(welcome);
    }

    private String reviewComment(String title) {
        String[] comments = {
                "Clear explanations and useful examples. Recommended.",
                "Good for revision before the exam; a few chapters are dense.",
                "Exactly what I needed for this semester.",
                "Well written, though the exercises get hard quickly.",
                "Helped me understand the basics. The library should stock more copies."
        };
        return comments[Math.abs(title.hashCode()) % comments.length];
    }
}
