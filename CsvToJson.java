import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public class CsvToJson {

    public static void main(String[] args) {
        if (args.length < 1) {
            System.err.println("用法: java CsvToJson <csv文件路径>");
            System.exit(1);
        }

        Path path = Paths.get(args[0]);
        if (!Files.exists(path)) {
            System.err.println("错误: 文件不存在 - " + path);
            System.exit(1);
        }
        if (!Files.isReadable(path)) {
            System.err.println("错误: 文件不可读 - " + path);
            System.exit(1);
        }

        try {
            List<String[]> rows = parseCsv(path);
            if (rows.isEmpty()) {
                System.err.println("错误: CSV文件为空");
                System.exit(1);
            }

            String[] headers = rows.get(0);
            StringBuilder json = new StringBuilder();
            json.append("[\n");

            for (int i = 1; i < rows.size(); i++) {
                String[] row = rows.get(i);
                json.append("  {");
                for (int j = 0; j < headers.length; j++) {
                    if (j > 0) json.append(", ");
                    json.append(escapeJsonString(headers[j])).append(": ");
                    String value = j < row.length ? row[j] : null;
                    if (value == null || value.isEmpty()) {
                        json.append("null");
                    } else {
                        json.append(escapeJsonString(value));
                    }
                }
                json.append("}");
                if (i < rows.size() - 1) json.append(",");
                json.append("\n");
            }

            json.append("]");
            System.out.println(json);

        } catch (IOException e) {
            System.err.println("错误: 读取文件失败 - " + e.getMessage());
            System.exit(1);
        } catch (CsvParseException e) {
            System.err.println("错误: CSV解析失败 - " + e.getMessage());
            System.exit(1);
        }
    }

    /**
     * 解析CSV文件，支持RFC 4180标准：
     * - 双引号包裹的字段（内含逗号、换行、引号）
     * - 双引号转义（""表示一个"）
     * - UTF-8编码，自动跳过BOM
     */
    private static List<String[]> parseCsv(Path path) throws IOException, CsvParseException {
        List<String[]> rows = new ArrayList<>();
        String content = readUtf8(path);

        int pos = 0;
        int len = content.length();
        int lineNum = 1;

        while (pos < len) {
            List<String> fields = new ArrayList<>();
            boolean rowDone = false;

            while (!rowDone && pos < len) {
                StringBuilder field = new StringBuilder();

                if (pos < len && content.charAt(pos) == '"') {
                    // 带引号的字段
                    pos++; // 跳过开头引号
                    while (pos < len) {
                        char c = content.charAt(pos);
                        if (c == '"') {
                            if (pos + 1 < len && content.charAt(pos + 1) == '"') {
                                // 转义的引号
                                field.append('"');
                                pos += 2;
                            } else {
                                // 字段结束引号
                                pos++;
                                break;
                            }
                        } else {
                            if (c == '\n') lineNum++;
                            field.append(c);
                            pos++;
                        }
                    }
                    // 引号后应是逗号、换行或EOF
                    if (pos < len) {
                        char next = content.charAt(pos);
                        if (next == ',') {
                            pos++;
                        } else if (next == '\r') {
                            pos++;
                            if (pos < len && content.charAt(pos) == '\n') pos++;
                            lineNum++;
                            rowDone = true;
                        } else if (next == '\n') {
                            pos++;
                            lineNum++;
                            rowDone = true;
                        } else {
                            throw new CsvParseException("第" + lineNum + "行: 引号字段后出现意外字符 '" + next + "'");
                        }
                    } else {
                        rowDone = true;
                    }
                } else {
                    // 无引号的字段
                    while (pos < len) {
                        char c = content.charAt(pos);
                        if (c == ',') {
                            pos++;
                            break;
                        } else if (c == '\r') {
                            pos++;
                            if (pos < len && content.charAt(pos) == '\n') pos++;
                            lineNum++;
                            rowDone = true;
                            break;
                        } else if (c == '\n') {
                            pos++;
                            lineNum++;
                            rowDone = true;
                            break;
                        } else {
                            field.append(c);
                            pos++;
                        }
                    }
                    if (pos >= len) rowDone = true;
                }

                fields.add(field.toString());
            }

            // 跳过尾部空行
            if (fields.size() == 1 && fields.get(0).isEmpty() && pos >= len) {
                break;
            }
            rows.add(fields.toArray(new String[0]));
        }

        return rows;
    }

    /**
     * 以UTF-8读取文件，自动跳过BOM头
     */
    private static String readUtf8(Path path) throws IOException {
        byte[] bytes = Files.readAllBytes(path);
        String content;
        // 检测UTF-8 BOM (EF BB BF)
        if (bytes.length >= 3 && (bytes[0] & 0xFF) == 0xEF
                && (bytes[1] & 0xFF) == 0xBB && (bytes[2] & 0xFF) == 0xBF) {
            content = new String(bytes, 3, bytes.length - 3, StandardCharsets.UTF_8);
        } else {
            content = new String(bytes, StandardCharsets.UTF_8);
        }
        return content;
    }

    /**
     * 将字符串转为合法的JSON字符串（带双引号包裹，特殊字符转义）
     */
    private static String escapeJsonString(String s) {
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"':  sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\b': sb.append("\\b");  break;
                case '\f': sb.append("\\f");  break;
                case '\n': sb.append("\\n");  break;
                case '\r': sb.append("\\r");  break;
                case '\t': sb.append("\\t");  break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        sb.append("\"");
        return sb.toString();
    }

    private static class CsvParseException extends Exception {
        CsvParseException(String message) {
            super(message);
        }
    }
}
