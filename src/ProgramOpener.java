import javax.swing.SwingUtilities;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

// Ищет программу по ярлыкам, открывает папки по пути к ней и ждёт «да» или «нет»
public class ProgramOpener {

    private record Program(String name, String shortcut, String target, double score) { }

    private List<Program> found = new ArrayList<>();
    private int index;
    private int job;          // растёт при отмене: старые потоки видят, что они не нужны
    private boolean needName; // сказали «открой» без названия
    private boolean asking;   // ждём «да» или «нет»
    private String status;    // что написать в окошке (null = ничего)
    private long hideAt;      // когда убрать итоговое сообщение (0 = не убирать)

    public boolean needsName() { return needName; }
    public boolean isAsking()  { return asking; }
    public String status() {
        return hideAt > 0 && System.currentTimeMillis() > hideAt ? null : status;
    }

    // Итоговое сообщение: видно 4 секунды
    private void finish(String message) {
        status = message;
        hideAt = System.currentTimeMillis() + 4000;
    }

    public void askName() {
        cancel();
        needName = true;
        status = "Что открыть?";
    }

    public void cancel() {
        job++;
        needName = false;
        asking = false;
        status = null;
        hideAt = 0;
    }

    public void search(String spoken) {
        cancel();
        int mine = job;
        status = "Ищу: " + spoken;
        background(() -> {
            List<Program> result = find(spoken);
            SwingUtilities.invokeLater(() -> {
                if (mine != job) return;
                found = result;
                index = 0;
                if (found.isEmpty()) {
                    finish("Не нашла: " + spoken);
                } else {
                    showPath();
                }
            });
        });
    }

    public void yes() {
        Program program = found.get(index);
        cancel();
        int mine = job;
        finish("Открываю " + program.name);
        background(() -> {
            String out = powershell("""
                    try { Invoke-Item -LiteralPath $env:LANA_FILE -ErrorAction Stop; 'OK' }
                    catch { [Console]::Error.WriteLine($_) }
                    """, program.shortcut);
            SwingUtilities.invokeLater(() -> {
                if (mine == job && !out.contains("OK")) {
                    finish("Не получилось открыть " + program.name);
                }
            });
        });
    }

    public void no() {
        asking = false;
        if (++index < found.size()) {
            showPath();
        } else {
            finish("Других вариантов нет");
        }
    }

    // Открывает в проводнике по очереди каждую папку и выделяет файл программы
    private void showPath() {
        Program program = found.get(index);
        int mine = ++job;
        status = "Иду к " + program.name + "…";
        background(() -> {
            powershell("""
                    $f = $env:LANA_FILE
                    $list = @()
                    $d = Split-Path $f -Parent
                    while ($d) { $list = ,$d + $list; $d = Split-Path $d -Parent }
                    $shell = New-Object -ComObject Shell.Application
                    $shell.Open($list[0])
                    Start-Sleep -Milliseconds 1500
                    $win = $shell.Windows() | Where-Object {
                        try { $_.Document.Folder.Self.Path.TrimEnd('\\') -eq $list[0].TrimEnd('\\') } catch { $false }
                    } | Select-Object -Last 1
                    for ($i = 1; $i -lt $list.Count; $i++) {
                        if ($win) { $win.Navigate($list[$i]) } else { $shell.Open($list[$i]) }
                        Start-Sleep -Milliseconds 1200
                    }
                    if ($win) {
                        $item = $win.Document.Folder.ParseName((Split-Path $f -Leaf))
                        if ($item) { $win.Document.SelectItem($item, 29) }
                    }
                    """, program.target);
            SwingUtilities.invokeLater(() -> {
                if (mine != job) return;
                asking = true;
                status = "Это " + program.name + "? Скажи «да» или «нет»";
            });
        });
    }

    private static List<Program> find(String spoken) {
        String wanted = alias(spoken);
        List<Program> result = new ArrayList<>();
        String out = powershell("""
                [Console]::OutputEncoding = [Text.Encoding]::UTF8
                $w = New-Object -ComObject WScript.Shell
                $dirs = 'CommonPrograms','Programs','DesktopDirectory','CommonDesktopDirectory' |
                    ForEach-Object { [Environment]::GetFolderPath($_) }
                Get-ChildItem $dirs -Recurse -Filter *.lnk -ErrorAction SilentlyContinue | ForEach-Object {
                    $t = $w.CreateShortcut($_.FullName).TargetPath
                    if ($t -like '*.exe') { "$($_.BaseName)|$($_.FullName)|$t" }
                }
                """, "");
        Set<String> seen = new HashSet<>();
        for (String line : out.split("\\R")) {
            String[] p = line.split("\\|");
            if (p.length != 3 || p[0].toLowerCase().matches(".*(uninstall|удал).*")) continue;
            double score = Match.score(wanted, p[0]);
            if (score >= 0.6 && seen.add(p[2].toLowerCase())) {
                result.add(new Program(p[0], p[1], p[2], score));
            }
        }
        result.sort((a, b) -> Double.compare(b.score, a.score));
        return result;
    }

    // programs.txt: строки вида  услышанное=название программы
    private static String alias(String spoken) {
        for (String file : new String[]{"programs.txt", "../programs.txt"}) {
            try {
                for (String line : Files.readAllLines(Paths.get(file), StandardCharsets.UTF_8)) {
                    String[] p = line.replace("\uFEFF", "").split("=", 2);
                    if (p.length == 2 && p[0].trim().equalsIgnoreCase(spoken)) return p[1].trim();
                }
            } catch (Exception e) {
                // файла нет: это нормально
            }
        }
        return spoken;
    }

    private static String powershell(String script, String file) {
        try {
            String code = Base64.getEncoder().encodeToString(script.getBytes(StandardCharsets.UTF_16LE));
            ProcessBuilder builder = new ProcessBuilder("powershell", "-NoProfile", "-EncodedCommand", code);
            builder.environment().put("LANA_FILE", file); // путь отдельно, чтобы кавычки в нём не мешали
            builder.redirectError(ProcessBuilder.Redirect.INHERIT);
            Process process = builder.start();
            String out = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            process.waitFor();
            return out;
        } catch (Exception e) {
            System.err.println("PowerShell не сработал: " + e);
            return "";
        }
    }

    private static void background(Runnable task) {
        Thread thread = new Thread(task);
        thread.setDaemon(true);
        thread.start();
    }
}
