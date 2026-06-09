import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * 轻量级CSV转JSON转换器
 * 从命令行接收CSV文件路径，解析后输出标准JSON数组到stdout
 */
public class CsvToJsonConverter {

    public static void main(String[] args) {
        if (args.length < 1) {
            System.err.println("错误: 请提供CSV文件路径");
            System.err.println("用法: java CsvToJsonConverter <csv文件路径>");
            System.exit(1);
        }

        String filePath = args[0];

        try {
            String json = convertCsvToJson(filePath);
            System.out.println(json);
        } catch (FileNotFoundException e) {
            System.err.println("错误: 文件不存在 - " + filePath);
            System.exit(1);
        } catch (IOException e) {
            System.err.println("错误: 读取文件失败 - " + e.getMessage());
            System.exit(1);
        } catch (Exception e) {
            System.err.println("错误: 转换失败 - " + e.getMessage());
            System.exit(1);
        }
    }

    /**
     * 将CSV文件转换为JSON数组
     */
    public static String convertCsvToJson(String filePath) throws IOException {
        List<String> lines = Files.readAllLines(Paths.get(filePath), StandardCharsets.UTF_8);

        if (lines.isEmpty()) {
            return "[]";
        }

        // 解析表头
        List<String> headers = parseCsvLine(lines.get(0));

        // 解析数据行
        List<List<String>> dataRows = new ArrayList<>();
        for (int i = 1; i < lines.size(); i++) {
            String line = lines.get(i).trim();
            if (!line.isEmpty()) {
                dataRows.add(parseCsvLine(line));
            }
        }

        // 构建JSON
        return buildJson(headers, dataRows);
    }

    /**
     * 解析CSV行，处理引号和转义
     */
    private static List<String> parseCsvLine(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder currentField = new StringBuilder();
        boolean inQuotes = false;
        int i = 0;

        while (i < line.length()) {
            char c = line.charAt(i);

            if (inQuotes) {
                if (c == '"') {
                    // 检查是否是转义的引号
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        currentField.append('"');
                        i += 2;
                    } else {
                        // 引号结束
                        inQuotes = false;
                        i++;
                    }
                } else {
                    currentField.append(c);
                    i++;
                }
            } else {
                if (c == '"') {
                    inQuotes = true;
                    i++;
                } else if (c == ',') {
                    fields.add(currentField.toString());
                    currentField = new StringBuilder();
                    i++;
                } else {
                    currentField.append(c);
                    i++;
                }
            }
        }

        // 添加最后一个字段
        fields.add(currentField.toString());

        return fields;
    }

    /**
     * 构建JSON数组
     */
    private static String buildJson(List<String> headers, List<List<String>> dataRows) {
        StringBuilder json = new StringBuilder();
        json.append("[\n");

        for (int i = 0; i < dataRows.size(); i++) {
            json.append("  {\n");
            List<String> row = dataRows.get(i);

            for (int j = 0; j < headers.size(); j++) {
                String key = headers.get(j);
                String value = j < row.size() ? row.get(j) : "";

                json.append("    \"").append(escapeJson(key)).append("\": ");
                json.append("\"").append(escapeJson(value)).append("\"");

                if (j < headers.size() - 1) {
                    json.append(",");
                }
                json.append("\n");
            }

            json.append("  }");
            if (i < dataRows.size() - 1) {
                json.append(",");
            }
            json.append("\n");
        }

        json.append("]");
        return json.toString();
    }

    /**
     * 转义JSON字符串中的特殊字符
     */
    private static String escapeJson(String str) {
        if (str == null) {
            return "";
        }

        return str.replace("\\", "\\\\")
                  .replace("\"", "\\\"")
                  .replace("\b", "\\b")
                  .replace("\f", "\\f")
                  .replace("\n", "\\n")
                  .replace("\r", "\\r")
                  .replace("\t", "\\t");
    }
}
