package backend;

import org.springframework.boot.SpringApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;


@org.springframework.boot.autoconfigure.SpringBootApplication
@EnableScheduling
public class SpringBootApplication {

	public static void main(String[] args) {
		// #region agent log
		agentLog("A", "SpringBootApplication.java:main:entry", "startup_begin",
				"{\"args\":\"" + esc(Arrays.toString(args)) + "\",\"cwd\":\"" + esc(System.getProperty("user.dir"))
						+ "\",\"javaVersion\":\"" + esc(System.getProperty("java.version"))
						+ "\",\"mainClass\":\"" + SpringBootApplication.class.getName()
						+ "\",\"classLoader\":\"" + esc(String.valueOf(SpringBootApplication.class.getClassLoader()))
						+ "\"}");
		// #endregion
		try {
			SpringApplication.run(SpringBootApplication.class, args);
			// #region agent log
			agentLog("E", "SpringBootApplication.java:main:success", "startup_success", "{}");
			// #endregion
		} catch (Throwable t) {
			// #region agent log
			agentLog("A", "SpringBootApplication.java:main:catch", "startup_failed",
					"{\"exceptionType\":\"" + esc(t.getClass().getName())
							+ "\",\"message\":\"" + esc(String.valueOf(t.getMessage()))
							+ "\",\"causeChain\":\"" + esc(causeChain(t))
							+ "\",\"metaDataClassHint\":\"" + esc(extractMetaDataClass(t))
							+ "\"}");
			agentLog("B", "SpringBootApplication.java:main:classpath", "classpath_sample",
					"{\"classpathLength\":" + String.valueOf(System.getProperty("java.class.path", "").length())
							+ ",\"hasTargetClasses\":" + System.getProperty("java.class.path", "").contains("target\\\\classes")
							+ ",\"workingDir\":\"" + esc(System.getProperty("user.dir")) + "\"}");
			agentLog("C", "SpringBootApplication.java:main:name-collision", "main_class_check",
					"{\"simpleName\":\"" + SpringBootApplication.class.getSimpleName()
							+ "\",\"annotationPresent\":"
							+ SpringBootApplication.class.isAnnotationPresent(
									org.springframework.boot.autoconfigure.SpringBootApplication.class)
							+ "}");
			agentLog("D", "SpringBootApplication.java:main:nested", "root_cause",
					"{\"rootType\":\"" + esc(rootCause(t).getClass().getName())
							+ "\",\"rootMessage\":\"" + esc(String.valueOf(rootCause(t).getMessage())) + "\"}");
			// #endregion
			throw t;
		}
	}

	// #region agent log
	private static void agentLog(String hypothesisId, String location, String message, String dataJson) {
		try {
			String line = "{\"sessionId\":\"fd45af\",\"runId\":\"pre-fix\",\"hypothesisId\":\"" + hypothesisId
					+ "\",\"location\":\"" + location + "\",\"message\":\"" + message
					+ "\",\"data\":" + dataJson + ",\"timestamp\":" + System.currentTimeMillis() + "}\n";
			Path logPath = Path.of("c:\\Users\\ThinkpadT580\\Desktop\\i-love-shopping1\\debug-fd45af.log");
			Files.writeString(logPath, line, StandardCharsets.UTF_8,
					StandardOpenOption.CREATE, StandardOpenOption.APPEND);
		} catch (Exception ignored) {
			// swallow — debug instrumentation must never mask the real failure
		}
	}

	private static String esc(String s) {
		if (s == null) {
			return "";
		}
		return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\r", "\\r").replace("\n", "\\n");
	}

	private static String causeChain(Throwable t) {
		StringBuilder sb = new StringBuilder();
		Throwable cur = t;
		int i = 0;
		while (cur != null && i < 12) {
			if (i > 0) {
				sb.append(" | ");
			}
			sb.append(cur.getClass().getSimpleName()).append(": ").append(cur.getMessage());
			cur = cur.getCause();
			i++;
		}
		return sb.toString();
	}

	private static Throwable rootCause(Throwable t) {
		Throwable cur = t;
		while (cur.getCause() != null && cur.getCause() != cur) {
			cur = cur.getCause();
		}
		return cur;
	}

	private static String extractMetaDataClass(Throwable t) {
		Throwable cur = t;
		while (cur != null) {
			String msg = cur.getMessage();
			if (msg != null && msg.contains("Unable to read meta-data for class ")) {
				return msg.substring(msg.indexOf("Unable to read meta-data for class ")
						+ "Unable to read meta-data for class ".length());
			}
			cur = cur.getCause();
		}
		return "";
	}
	// #endregion

}
