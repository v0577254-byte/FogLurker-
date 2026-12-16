import com.foglurker.client.SplashPool;
import java.io.ByteArrayInputStream;
import java.io.FileNotFoundException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.Random;

/** Run with assertions enabled, from either project root. No game runtime required. */
public class SplashPoolTest {
    public static void main(String[] args) throws Exception {
        if (!SplashPoolTest.class.desiredAssertionStatus()) throw new IllegalStateException("Use -ea");
        Path file = Path.of("src/main/resources/assets/foglurker/texts/splashes.txt");
        String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file)));
        assert hash.equals("e1e40bfe6313c3e9be5bd38edfeb141675000035e9aa79f152c6326ae0509c7c");
        var expected = Files.readAllLines(file, StandardCharsets.UTF_8);
        assert expected.size() == 50 && new HashSet<>(expected).size() == 50;
        assert expected.stream().noneMatch(String::isBlank);
        var pool = new SplashPool();
        var rng = new Random(1224);
        var control = new Random(1224);
        assert pool.choose(100, rng) == null;
        pool.reload(() -> Files.newInputStream(file));
        assert pool.choose(0, rng) == null;
        var seen = new HashSet<String>();
        int selected = 0;
        for (int i = 0; i < 10000; i++) {
            String actual = pool.choose(75, rng);
            if (control.nextInt(100) < 75) {
                assert expected.get(control.nextInt(50)).equals(actual);
                seen.add(actual);
                selected++;
            } else {
                assert actual == null;
            }
        }
        assert seen.equals(new HashSet<>(expected));
        for (int i = 0; i < 1000; i++) assert expected.contains(pool.choose(100, rng));
        pool.reload(() -> new ByteArrayInputStream("Brume…\n \nBrume…\n".getBytes(StandardCharsets.UTF_8)));
        assert "Brume…".equals(pool.choose(100, rng));
        pool.reload(() -> { throw new FileNotFoundException(); });
        assert pool.choose(100, rng) == null;
        pool.reload(() -> Files.newInputStream(file));
        assert expected.contains(pool.choose(100, rng));
        pool.reload(() -> new ByteArrayInputStream(new byte[]{65, 10, (byte) 0xff}));
        assert pool.choose(100, rng) == null;
        pool.reload(() -> new ByteArrayInputStream(new byte[0]));
        assert pool.choose(100, rng) == null;
        System.out.println("Passed: 50 lines, " + selected + "/10000 custom at 75%, endpoints and reloads");
    }
}
