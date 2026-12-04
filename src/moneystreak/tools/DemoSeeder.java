package moneystreak.tools;

import moneystreak.manager.BudgetManager;
import moneystreak.manager.TransactionManager;
import moneystreak.model.Budget;
import moneystreak.model.Transaction;
import moneystreak.store.DataStore;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 인터뷰 시연용 데이터 시드 도구. 실제 제출 기능이 아니라 데모 준비용 스크립트다.
 * data/ 폴더의 transactions.json / budgets.json / streak.json / group_ranking.json을
 * 전부 지우고, 지정한 시나리오에 맞게 새로 만든다. 모든 날짜는 "실행 시점의 오늘"을
 * 기준으로 계산하므로, 데모 당일 바로 실행하면 항상 올바른 날짜로 세팅된다.
 *
 * 사용법: java -cp out moneystreak.tools.DemoSeeder <시나리오>
 */
public class DemoSeeder {

    // "나"를 가리키는 고정 식별자 (그룹 경쟁 랭킹에서 "(나)" 판정에 쓰임).
    private static final String MY_ID = "demo-me-0000-0000-0000-000000000000";

    public static void main(String[] args) throws Exception {
        if (args.length < 1) {
            printUsage();
            return;
        }
        String scenario = args[0];
        Path dataDir = Paths.get("data");
        Files.createDirectories(dataDir);
        backupOriginalDataOnce(dataDir);
        clearManagedFiles(dataDir);

        LocalDate today = LocalDate.now();

        switch (scenario) {
            case "normal":
                seedNormal(dataDir, today);
                break;
            case "promotion-before":
                seedPromotion(dataDir, today, false);
                break;
            case "promotion-after":
                seedPromotion(dataDir, today, true);
                break;
            case "demotion-before":
                seedDemotion(dataDir, today, false);
                break;
            case "demotion-after":
                seedDemotion(dataDir, today, true);
                break;
            default:
                System.out.println("알 수 없는 시나리오: " + scenario);
                printUsage();
                return;
        }
        System.out.println("시드 완료: " + scenario + " (오늘=" + today + ")");
    }

    private static void printUsage() {
        System.out.println("사용법: seed_demo.bat <시나리오>");
        System.out.println("시나리오 목록:");
        System.out.println("  normal            - 메인/통계/그룹경쟁 데모용 종합 데이터");
        System.out.println("  promotion-before  - 승급 직전 상태 (실버, 660/700)");
        System.out.println("  promotion-after   - 재실행하면 승급(골드)되는 상태");
        System.out.println("  demotion-before   - 강등 직전 상태 (골드, 이번달 420점)");
        System.out.println("  demotion-after    - 재실행하면 강등(실버) + 스트릭 끊김을 보여주는 상태");
    }

    private static void clearManagedFiles(Path dataDir) throws Exception {
        for (String f : new String[]{"transactions.json", "budgets.json", "streak.json", "group_ranking.json"}) {
            Files.deleteIfExists(dataDir.resolve(f));
        }
    }

    /**
     * 데모 시드를 처음 실행하는 그 순간의 data/ 내용을 딱 한 번만 data_backup_original/ 에
     * 복사해둔다. 이미 백업이 있으면 건드리지 않는다 (시나리오를 여러 번 바꿔도, 원래
     * 데이터가 계속 데모 데이터로 덮어써지는 걸 막기 위함). 데모가 다 끝난 뒤 이 폴더의
     * 내용을 도로 data/ 에 복사해 넣으면 원래 상태로 되돌릴 수 있다.
     */
    private static void backupOriginalDataOnce(Path dataDir) throws Exception {
        Path backupDir = dataDir.toAbsolutePath().getParent().resolve("data_backup_original");
        if (Files.exists(backupDir)) {
            return;
        }
        String[] managedFiles = {"transactions.json", "budgets.json", "streak.json", "group_ranking.json", "categories.json"};
        boolean hasAnything = false;
        for (String f : managedFiles) {
            if (Files.exists(dataDir.resolve(f))) {
                hasAnything = true;
                break;
            }
        }
        if (!hasAnything) {
            return;
        }
        Files.createDirectories(backupDir);
        for (String f : managedFiles) {
            Path src = dataDir.resolve(f);
            if (Files.exists(src)) {
                Files.copy(src, backupDir.resolve(f), StandardCopyOption.REPLACE_EXISTING);
            }
        }
        System.out.println("기존 data/ 내용을 " + backupDir + " 에 백업해뒀어 (최초 1회만).");
    }

    // ---------- 공통 유틸 ----------

    private static DataStore newStore(Path dataDir) {
        return new DataStore(dataDir.toString());
    }

    private static void addTx(TransactionManager tm, LocalDate date, Transaction.Type type,
                               String category, long amount, String memo) {
        tm.add(date, type, category, amount, memo);
    }

    private static void writeStreak(DataStore store, String tier, int tierProgressScore, int monthlyScore,
                                     int currentStreakDays, int freezeCount, YearMonth scoringMonth,
                                     boolean budgetBreached, List<String> badges,
                                     LocalDate lastActivityDate, LocalDate lastProcessedDate) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("currentStreakDays", currentStreakDays);
        m.put("freezeCount", freezeCount);
        m.put("currentTier", tier);
        m.put("tierProgressScore", tierProgressScore);
        m.put("monthlyScore", monthlyScore);
        m.put("scoringMonth", scoringMonth.toString());
        m.put("budgetBreachedThisMonth", budgetBreached);
        m.put("badges", new ArrayList<Object>(badges));
        m.put("lastActivityDate", lastActivityDate == null ? null : lastActivityDate.toString());
        m.put("lastProcessedDate", lastProcessedDate == null ? null : lastProcessedDate.toString());
        store.write("streak.json", m);
    }

    private static void writeGroupRanking(DataStore store, String myNickname, String myTier,
                                           int myProgress, double myCompliance, int myStreak) {
        List<Object> entries = new ArrayList<>();
        Map<String, Object> me = new LinkedHashMap<>();
        me.put("id", MY_ID);
        me.put("nickname", myNickname);
        me.put("tier", myTier);
        me.put("tierProgressScore", myProgress);
        me.put("budgetComplianceRate", myCompliance);
        me.put("streakDays", myStreak);
        entries.add(me);

        Map<String, Object> root = new LinkedHashMap<>();
        root.put("myId", MY_ID);
        root.put("myNickname", myNickname);
        root.put("entries", entries);
        store.write("group_ranking.json", root);
    }

    /** "가져오기" 시연용 친구 export 파일들을 demo_data/friends/ 에 만든다 (시나리오와 무관, 고정값). */
    private static void writeFriendFiles(Path dataDir) throws Exception {
        Path friendsDir = dataDir.toAbsolutePath().getParent().resolve("demo_data").resolve("friends");
        Files.createDirectories(friendsDir);
        writeFriend(friendsDir.resolve("friend_honggildong.json"), "friend-1111-1111-1111-111111111111",
                "홍길동", "GOLD", 350, 1.0, 21);
        writeFriend(friendsDir.resolve("friend_jeonwoochi.json"), "friend-2222-2222-2222-222222222222",
                "전우치", "DIAMOND", 1200, 0.75, 45);
        writeFriend(friendsDir.resolve("friend_anonymous.json"), "friend-3333-3333-3333-333333333333",
                "익명의 도전자", "SILVER", 450, 1.0, 9);
        writeFriend(friendsDir.resolve("friend_codemaster.json"), "friend-4444-4444-4444-444444444444",
                "코드마스터", "CHALLENGER", 0, 1.0, 100);
    }

    private static void writeFriend(Path path, String id, String nickname, String tier,
                                     int progress, double compliance, int streak) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("nickname", nickname);
        m.put("tier", tier);
        m.put("tierProgressScore", progress);
        m.put("budgetComplianceRate", compliance);
        m.put("streakDays", streak);
        DataStore.writeToPath(path, m);
    }

    // ---------- 시나리오별 시드 ----------

    /** 메인/통계·예산/그룹경쟁 전체를 보여주기 위한 종합 데모 데이터. */
    private static void seedNormal(Path dataDir, LocalDate today) throws Exception {
        DataStore store = newStore(dataDir);
        TransactionManager tm = new TransactionManager(store);
        YearMonth month = YearMonth.from(today);

        // 최근 15일 연속 기록 (어제까지) — "15일 연속" 표시와 캘린더가 실제로 일치하도록
        // 날짜를 "오늘" 기준 상대 날짜로 잡는다. 오늘이 월초라 일부가 지난달로 넘어가도
        // 괜찮다 — 스트릭은 달력의 달 구분과 무관하게 이어지는 개념이라 자연스럽다
        // (지난달 치는 캘린더에서 "◀"로 넘기면 보인다).
        String[] cats = {"식비", "카페", "교통", "쇼핑", "식비", "카페", "식비",
                "교통", "쇼핑", "카페", "식비", "구독", "카페", "식비", "쇼핑"};
        long[] amts = {12_000, 5_000, 1_500, 20_000, 9_000, 4_800, 15_000,
                1_500, 18_000, 5_200, 11_000, 9_900, 5_000, 8_000, 22_000};
        for (int i = 0; i < 15; i++) {
            LocalDate d = today.minusDays(15 - i); // 15일 전 ~ 어제
            addTx(tm, d, Transaction.Type.EXPENSE, cats[i], amts[i], "일상 지출");
        }

        // "이번 달" 범위 안에 반드시 들어가는 고정 지출 (오늘이 이번 달 며칠째든 상관없이
        // 예산 경고 데모가 항상 성립하도록 하기 위함).
        addTx(tm, month.atDay(1), Transaction.Type.INCOME, "기타", 2_500_000, "급여");
        addTx(tm, month.atDay(1), Transaction.Type.EXPENSE, "주거", 550_000, "월세");
        addTx(tm, today, Transaction.Type.EXPENSE, "카페", 5_000, "오늘의 커피");
        addTx(tm, today, Transaction.Type.EXPENSE, "식비", 12_000, "오늘 점심");

        // 지금까지 넣은 거래 중 실제로 "이번 달"에 해당하는 것만 합산해서, 거기 맞춰
        // 예산 한도를 역산한다 — 오늘이 월초라 이번 달 거래가 며칠 안 되더라도 항상
        // 전체 84%·카페 84%(경고) vs 식비 22%(여유, 대조용) 비율이 나오게 하기 위함.
        List<Transaction> monthTx = tm.getByMonth(month);
        long totalSpent = 0, cafeSpent = 0, foodSpent = 0;
        for (Transaction t : monthTx) {
            if (t.getType() != Transaction.Type.EXPENSE) continue;
            totalSpent += t.getAmount();
            if ("카페".equals(t.getCategory())) cafeSpent += t.getAmount();
            if ("식비".equals(t.getCategory())) foodSpent += t.getAmount();
        }

        BudgetManager bm = new BudgetManager(store);
        Budget budget = new Budget(month, Math.round(totalSpent / 0.84));
        budget.setCategoryLimit("카페", Math.round(cafeSpent / 0.84));
        budget.setCategoryLimit("식비", Math.round(foodSpent / 0.22));
        bm.setBudget(budget);

        writeStreak(store, "GOLD", 820, 820, 15, 1, month, false,
                List.of("실버 승급", "골드 승급"), today.minusDays(1), today.minusDays(1));
        writeGroupRanking(store, "이로운", "GOLD", 820, 0.85, 15);
        writeFriendFiles(dataDir);
    }

    /**
     * 승급 시연: SILVER(660/700) 상태에서 "어제" 치 거래 1건이 추가로 채점되면
     * 700점을 넘겨 GOLD로 승급한다 (660+100=760 -> 700 차감 후 60 이월, 스트릭 9->10).
     * 예산은 일부러 설정하지 않는다 (로그한 날 = 무조건 +100으로 단순화해서, 오직
     * 승급 로직만 깔끔하게 보여주기 위함).
     *
     * "9일 연속"이라는 표시가 캘린더랑 실제로 맞도록, before/after 각각 그 날짜만큼
     * 매일 거래를 채워 넣는다 (before: 어제까지 9일 연속 / after: 그제까지 9일 연속 +
     * 재실행하면 채점될 "어제" 치 1건 추가 = 처리 후 10일 연속).
     */
    private static void seedPromotion(Path dataDir, LocalDate today, boolean after) throws Exception {
        DataStore store = newStore(dataDir);
        TransactionManager tm = new TransactionManager(store);
        LocalDate yesterday = today.minusDays(1);

        if (!after) {
            for (int i = 8; i >= 0; i--) {
                LocalDate d = yesterday.minusDays(i); // 어제로부터 9일 전 ~ 어제
                addTx(tm, d, Transaction.Type.EXPENSE, "식비", 10_000 + i * 300, "일상 지출");
            }
        } else {
            for (int i = 9; i >= 1; i--) {
                LocalDate d = yesterday.minusDays(i); // 어제로부터 10일 전 ~ 그제
                addTx(tm, d, Transaction.Type.EXPENSE, "식비", 10_000 + i * 300, "일상 지출");
            }
            // 승급을 유발하는, 아직 채점 전인 "어제" 치 기록. 재실행(=다음날 앱을 켠
            // 상황을 흉내)하면 바로 이 기록이 채점되면서 10일째로 이어진다.
            addTx(tm, yesterday, Transaction.Type.EXPENSE, "카페", 4_500, "스타벅스");
        }

        new BudgetManager(store); // 예산 미설정 유지

        YearMonth yesterdayMonth = YearMonth.from(yesterday);
        LocalDate baseline = after ? today.minusDays(2) : yesterday;
        writeStreak(store, "SILVER", 660, 660, 9, 1, yesterdayMonth, false,
                List.of("실버 승급"), baseline, baseline);
        writeGroupRanking(store, "이로운", "SILVER", 660, 1.0, 9);
        writeFriendFiles(dataDir);
    }

    /**
     * 강등 시연: GOLD 상태에서 이번 달 420점(유지 요구치 700점 미달)만 모은 채 방치하면,
     * 다음날 앱을 켜는 순간 월 마감 처리가 돌면서 SILVER로 강등되고, 거기에 더해
     * "어제"도 기록이 없어서 스트릭까지 0으로 끊긴다.
     * scoringMonth를 한 달 전으로 되돌려 두면, "어제" 치를 채점하는 시점에 정확히
     * 한 번의 월 마감(강등 판정)이 일어나도록 만들 수 있다 — 실제 달력에서 월이
     * 바뀌는 걸 기다릴 필요가 없다.
     */
    private static void seedDemotion(Path dataDir, LocalDate today, boolean after) throws Exception {
        DataStore store = newStore(dataDir);
        TransactionManager tm = new TransactionManager(store);
        LocalDate yesterday = today.minusDays(1);

        // 방치되기 전에도 가끔은 기록했다는 걸 보여주는, 한참 지난 과거 내역.
        addTx(tm, yesterday.minusDays(18), Transaction.Type.EXPENSE, "식비", 15_000, "오랜만의 외식");
        addTx(tm, yesterday.minusDays(14), Transaction.Type.EXPENSE, "쇼핑", 30_000, "생필품");

        if (!after) {
            // "2일 연속"이라는 표시와 맞도록, 처리된 마지막 2일(그제·어제)은 기록이 있다.
            addTx(tm, yesterday.minusDays(1), Transaction.Type.EXPENSE, "카페", 4_500, "커피");
            addTx(tm, yesterday, Transaction.Type.EXPENSE, "식비", 9_000, "편의점");
        } else {
            // 재실행 시 채점될 "어제"는 일부러 기록을 비워 둔다 (방치 -> 강등 + 스트릭
            // 끊김을 같이 보여주기 위함). 대신 그 직전 2일(그제 기준 2일 연속)까지는
            // 기록이 있었다는 설정을 유지한다 — baseline 스트릭 2와 캘린더가 맞도록.
            addTx(tm, yesterday.minusDays(2), Transaction.Type.EXPENSE, "카페", 4_500, "커피");
            addTx(tm, yesterday.minusDays(1), Transaction.Type.EXPENSE, "식비", 9_000, "편의점");
        }

        new BudgetManager(store); // 예산 미설정 유지

        YearMonth yesterdayMonth = YearMonth.from(yesterday);
        YearMonth scoringMonth = after ? yesterdayMonth.minusMonths(1) : yesterdayMonth;
        LocalDate baseline = after ? today.minusDays(2) : yesterday;

        writeStreak(store, "GOLD", 850, 420, 2, 0, scoringMonth, false,
                List.of("골드 승급"), baseline, baseline);
        writeGroupRanking(store, "이로운", "GOLD", 850, 1.0, 2);
        writeFriendFiles(dataDir);
    }
}
