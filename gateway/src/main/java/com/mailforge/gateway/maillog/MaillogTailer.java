package com.mailforge.gateway.maillog;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Follows the Postfix log file (tail -F semantics, survives "postfix logrotate")
 * and remembers its position in the database so a restart does not lose events.
 */
public final class MaillogTailer implements Runnable {

    private static final Logger log = LoggerFactory.getLogger(MaillogTailer.class);
    private static final Duration POLL_INTERVAL = Duration.ofMillis(500);
    private static final Duration CURSOR_SAVE_INTERVAL = Duration.ofSeconds(2);

    private final Path path;
    private final DeliveryRecorder recorder;
    private final DataSource dataSource;

    private FileChannel channel;
    private String fileKey;
    private long position;
    private long savedPosition = -1;
    private Instant lastCursorSave = Instant.EPOCH;
    private final ByteBuffer buffer = ByteBuffer.allocate(64 * 1024);
    private final StringBuilder partialLine = new StringBuilder();

    public MaillogTailer(Path path, DeliveryRecorder recorder, DataSource dataSource) {
        this.path = path;
        this.recorder = recorder;
        this.dataSource = dataSource;
    }

    @Override
    public void run() {
        log.info("following {}", path);
        while (!Thread.currentThread().isInterrupted()) {
            try {
                step();
                Thread.sleep(POLL_INTERVAL);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (Exception e) {
                log.warn("mail log reader error: {}", e.getMessage());
                closeQuietly();
                sleepQuietly(Duration.ofSeconds(5));
            }
        }
    }

    void step() throws IOException, SQLException {
        if (channel == null && !open()) {
            return;
        }
        readAvailable();
        String currentKey = keyOf(path);
        if (currentKey != null && !currentKey.equals(fileKey)) {
            readAvailable();
            log.info("mail log rotated, switching to new file");
            closeQuietly();
            fileKey = null;
            position = 0;
            open();
        } else if (channel.size() < position) {
            position = 0;
            channel.position(0);
        }
        saveCursorIfDue();
    }

    private boolean open() throws IOException, SQLException {
        String key = keyOf(path);
        if (key == null) {
            return false;
        }
        channel = FileChannel.open(path, StandardOpenOption.READ);
        long startAt = 0;
        if (fileKey == null) {
            Cursor cursor = loadCursor();
            if (cursor != null && cursor.fileKey().equals(key) && cursor.position() <= channel.size()) {
                startAt = cursor.position();
            }
        }
        fileKey = key;
        position = startAt;
        channel.position(position);
        partialLine.setLength(0);
        return true;
    }

    private void readAvailable() throws IOException, SQLException {
        while (true) {
            buffer.clear();
            int read = channel.read(buffer);
            if (read <= 0) {
                return;
            }
            buffer.flip();
            String chunk = StandardCharsets.UTF_8.decode(buffer).toString();
            int start = 0;
            int newline;
            while ((newline = chunk.indexOf('\n', start)) >= 0) {
                partialLine.append(chunk, start, newline);
                handleLine(partialLine.toString());
                partialLine.setLength(0);
                start = newline + 1;
            }
            partialLine.append(chunk, start, chunk.length());
            position = channel.position() - partialLine.toString().getBytes(StandardCharsets.UTF_8).length;
        }
    }

    private void handleLine(String line) throws SQLException {
        var event = MaillogParser.parse(line);
        if (event.isPresent()) {
            recorder.record(event.get());
        }
    }

    private void saveCursorIfDue() throws SQLException {
        Instant now = Instant.now();
        if (position == savedPosition || lastCursorSave.plus(CURSOR_SAVE_INTERVAL).isAfter(now)) {
            return;
        }
        try (Connection connection = dataSource.getConnection();
             PreparedStatement upsert = connection.prepareStatement("""
                     INSERT INTO maillog_cursor (id, file_key, position, updated_at) VALUES (1, ?, ?, now())
                     ON CONFLICT (id) DO UPDATE SET file_key = EXCLUDED.file_key,
                         position = EXCLUDED.position, updated_at = now()
                     """)) {
            upsert.setString(1, fileKey);
            upsert.setLong(2, position);
            upsert.executeUpdate();
        }
        savedPosition = position;
        lastCursorSave = now;
    }

    private Cursor loadCursor() throws SQLException {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement select = connection.prepareStatement(
                     "SELECT file_key, position FROM maillog_cursor WHERE id = 1");
             ResultSet rs = select.executeQuery()) {
            return rs.next() ? new Cursor(rs.getString(1), rs.getLong(2)) : null;
        }
    }

    private static String keyOf(Path path) throws IOException {
        try {
            Object key = Files.getAttribute(path, "unix:ino");
            return String.valueOf(key);
        } catch (NoSuchFileException e) {
            return null;
        } catch (UnsupportedOperationException | IllegalArgumentException e) {
            Object key = Files.readAttributes(path, java.nio.file.attribute.BasicFileAttributes.class).fileKey();
            return String.valueOf(key);
        }
    }

    private void closeQuietly() {
        if (channel != null) {
            try {
                channel.close();
            } catch (IOException ignored) {
                // nothing to do
            }
            channel = null;
        }
    }

    private static void sleepQuietly(Duration duration) {
        try {
            Thread.sleep(duration);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private record Cursor(String fileKey, long position) {}
}
