package com.mailforge.gateway;

import com.mailforge.gateway.auth.AuthProtocolHandler;
import com.mailforge.gateway.auth.JdbcLoginVerifier;
import com.mailforge.gateway.db.Database;
import com.mailforge.gateway.maillog.DeliveryRecorder;
import com.mailforge.gateway.maillog.MaillogTailer;
import com.mailforge.gateway.net.LineServer;
import com.mailforge.gateway.policy.PendingMessageIds;
import com.mailforge.gateway.policy.PolicyEngine;
import com.mailforge.gateway.policy.PolicyProtocolHandler;
import com.mailforge.gateway.policy.SenderAccountRepository;
import com.mailforge.gateway.policy.SendCounterRepository;
import com.mailforge.gateway.policy.OutboundMessageRepository;
import java.time.Clock;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class GatewayApplication {

    private static final Logger log = LoggerFactory.getLogger(GatewayApplication.class);

    public static void main(String[] args) throws Exception {
        GatewayConfig config = GatewayConfig.fromEnv(System.getenv());
        DataSource dataSource = Database.connect(config);
        Clock clock = Clock.systemUTC();

        var verifier = new JdbcLoginVerifier(dataSource, clock, config.smtpModule(), config.inboxModule());
        var pendingMessageIds = new PendingMessageIds(clock);
        var policyEngine = new PolicyEngine(
                new SenderAccountRepository(dataSource, clock),
                new SendCounterRepository(dataSource),
                new OutboundMessageRepository(dataSource, pendingMessageIds),
                clock);

        var authServer = new LineServer("auth", config.authPort(), () -> new AuthProtocolHandler(verifier));
        var policyServer = new LineServer("policy", config.policyPort(), () -> new PolicyProtocolHandler(policyEngine));
        var tailer = new MaillogTailer(config.maillogPath(), new DeliveryRecorder(dataSource, pendingMessageIds), dataSource);

        authServer.start();
        policyServer.start();
        Thread.ofPlatform().name("maillog-tailer").daemon(true).start(tailer);
        log.info("mailforge-gateway started (smtp={}, inbox={})", config.smtpModule(), config.inboxModule());
        Thread.currentThread().join();
    }

    private GatewayApplication() {}
}
