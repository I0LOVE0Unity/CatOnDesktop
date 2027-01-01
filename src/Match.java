// Сравнивает услышанное по-русски с названием программы по-английски
public class Match {

    // 1 = совпадает полностью, 0 = ничего общего
    public static double score(String spoken, String name) {
        String a = simple(spoken);
        double best = similar(a, simple(name));
        for (String word : name.split(" ")) {
            if (word.length() > 2) {
                best = Math.max(best, similar(a, simple(word)) - 0.05);
            }
        }
        return best;
    }

    private static String simple(String text) {
        String ru = "абвгдеёжзийклмнопрстуфхцчшщъыьэюя";
        String[] en = {"a","b","v","g","d","e","e","j","z","i","i","k","l","m","n","o","p","r","s","t",
                       "u","f","h","ts","ch","sh","sh","","i","","e","u","ya"};
        StringBuilder out = new StringBuilder();
        for (char c : text.toLowerCase().toCharArray()) {
            int i = ru.indexOf(c);
            if (i >= 0) out.append(en[i]);
            else if (Character.isLetterOrDigit(c)) out.append(c);
        }
        return out.toString().replace("ch", "h").replace("ck", "k").replace("c", "k")
                .replace("w", "v").replace("ph", "f").replace("ea", "i")
                .replaceAll("(.)\\1", "$1").replaceAll("e$", "");
    }

    private static double similar(String a, String b) {
        if (a.isEmpty() || b.isEmpty()) return 0;
        int[] row = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) row[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            int diagonal = row[0];
            row[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int old = row[j];
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                row[j] = Math.min(diagonal + cost, Math.min(row[j], row[j - 1]) + 1);
                diagonal = old;
            }
        }
        return 1 - (double) row[b.length()] / Math.max(a.length(), b.length());
    }
}
