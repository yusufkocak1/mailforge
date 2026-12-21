package com.mailforge.delivery;

import com.mailforge.delivery.DeliveryDtos.DeliveryPage;
import com.mailforge.delivery.DeliveryDtos.DeliveryRow;
import com.mailforge.delivery.DeliveryDtos.Overview;
import com.mailforge.delivery.DeliveryQueryService.Filter;
import com.mailforge.security.TenantContext;
import com.mailforge.tenant.ModuleGuard;
import com.mailforge.tenant.Tenant;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DeliveryController {

    private static final int EXPORT_LIMIT = 50_000;

    private final DeliveryQueryService service;
    private final TenantContext context;
    private final ModuleGuard moduleGuard;

    public DeliveryController(DeliveryQueryService service, TenantContext context, ModuleGuard moduleGuard) {
        this.service = service;
        this.context = context;
        this.moduleGuard = moduleGuard;
    }

    @GetMapping("/api/overview")
    public Overview overview() {
        return service.overview(context.tenant());
    }

    @GetMapping("/api/deliveries")
    public DeliveryPage list(@RequestParam(required = false) String status,
                             @RequestParam(required = false) String q,
                             @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
                             @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
                             @RequestParam(defaultValue = "0") int page,
                             @RequestParam(defaultValue = "50") int size) {
        Tenant tenant = smtpTenant();
        return service.search(tenant.getId(), new Filter(status, q, from, to), Math.max(page, 0),
                Math.min(Math.max(size, 1), 200));
    }

    @GetMapping("/api/deliveries/export")
    public void export(@RequestParam(required = false) String status,
                       @RequestParam(required = false) String q,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
                       HttpServletResponse response) throws IOException {
        Tenant tenant = smtpTenant();
        response.setContentType("text/csv; charset=UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename=\"deliveries.csv\"");
        PrintWriter writer = new PrintWriter(response.getOutputStream(), false, StandardCharsets.UTF_8);
        writer.print('\uFEFF');
        writer.println("occurred_at,status,recipient,sender,login,queue_id,message_id,dsn,detail");
        service.stream(tenant.getId(), new Filter(status, q, from, to), EXPORT_LIMIT, row -> writeRow(writer, row));
        writer.flush();
    }

    private static void writeRow(PrintWriter writer, DeliveryRow row) {
        writer.println(String.join(",", csv(row.occurredAt().toString()), csv(row.status()), csv(row.recipient()),
                csv(row.sender()), csv(row.login()), csv(row.queueId()), csv(row.messageIdHeader()), csv(row.dsn()),
                csv(row.detail())));
        if (writer.checkError()) {
            throw new UncheckedIOException(new IOException("client closed the export"));
        }
    }

    /** Quotes every field and neutralises spreadsheet formulas. */
    static String csv(String value) {
        if (value == null) {
            return "";
        }
        String safe = !value.isEmpty() && "=+-@".indexOf(value.charAt(0)) >= 0 ? "'" + value : value;
        return "\"" + safe.replace("\"", "\"\"") + "\"";
    }

    private Tenant smtpTenant() {
        Tenant tenant = context.tenant();
        moduleGuard.requireSmtp(tenant);
        return tenant;
    }
}
