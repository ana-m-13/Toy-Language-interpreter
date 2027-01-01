package interpreter;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

class MainTest {
    @TempDir
    Path dir;

    @Test
    @Timeout(20)
    void startupRejectsInvalidExamplesAndValidProgramsStillRunFromTheMenu() throws Exception {
        String executable = System.getProperty("os.name").startsWith("Windows") ? "java.exe" : "java";
        Path java = Path.of(System.getProperty("java.home"), "bin", executable);
        Path classes = Path.of(Main.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        Path output = dir.resolve("console.txt");
        Process process = new ProcessBuilder(java.toString(), "-cp", classes.toString(), "interpreter.Main")
                .directory(dir.toFile())
                .redirectErrorStream(true)
                .redirectOutput(output.toFile())
                .start();
        try {
            try (var input = process.getOutputStream()) {
                input.write("12\n13\n1\n0\n".getBytes(StandardCharsets.UTF_8));
            }
            assertTrue(process.waitFor(10, TimeUnit.SECONDS), "menu process did not finish");
            assertEquals(0, process.exitValue());

            String console = Files.readString(output);
            assertTrue(console.contains("Example 12 rejected by the type checker:"), console);
            assertTrue(console.contains("Example 13 rejected by the type checker:"), console);
            for (int i = 1; i <= 11; i++) {
                assertTrue(Pattern.compile("(?m)^\\s*" + i + ": ").matcher(console).find(),
                        "missing menu option " + i);
            }
            assertFalse(Pattern.compile("(?m)^\\s*(12|13): ").matcher(console).find());
            assertEquals(2, console.lines().filter(line -> line.contains("Invalid option")).count());
            assertFalse(console.contains("Error:"), console);

            assertTrue(Files.readString(dir.resolve("log1.txt")).contains("Out:\n2\n"));
            assertFalse(Files.exists(dir.resolve("log12.txt")));
            assertFalse(Files.exists(dir.resolve("log13.txt")));
        } finally {
            process.destroyForcibly();
        }
    }
}
