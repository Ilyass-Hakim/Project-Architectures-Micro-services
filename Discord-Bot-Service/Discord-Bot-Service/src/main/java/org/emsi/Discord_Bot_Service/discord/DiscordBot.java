package org.emsi.Discord_Bot_Service.discord;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;

import org.emsi.Discord_Bot_Service.agent.AiAgentClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.JDABuilder;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.requests.GatewayIntent;

@Component
@ConditionalOnProperty(prefix = "discord.bot", name = "token")
public class DiscordBot extends ListenerAdapter implements DisposableBean {

    static final String HELP = """
            Bonjour ! Je suis l'assistant de la banque EBank.
            Écris-moi en message privé, ou mentionne-moi dans un salon, par exemple :
            @EBank Quels sont les comptes de Imane ?""";

    static final String ERROR = "Désolé, je n'ai pas pu traiter ta demande. Réessaie dans un instant.";

    private static final Pattern MENTION = Pattern.compile("<@!?\\d+>");
    private static final Logger log = LoggerFactory.getLogger(DiscordBot.class);

    private final AiAgentClient agentClient;
    private final String token;
    private final ExecutorService executor = Executors.newFixedThreadPool(4);
    private JDA jda;

    public DiscordBot(AiAgentClient agentClient, @Value("${discord.bot.token}") String token) {
        this.agentClient = agentClient;
        this.token = token;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void start() {
        try {
            jda = JDABuilder.createLight(token, EnumSet.of(GatewayIntent.GUILD_MESSAGES, GatewayIntent.DIRECT_MESSAGES))
                    .addEventListeners(this)
                    .build();
            log.info("Discord bot started");
        }
        catch (RuntimeException e) {
            log.error("Discord bot could not start, check DISCORD_BOT_TOKEN", e);
        }
    }

    @Override
    public void onMessageReceived(MessageReceivedEvent event) {
        if (event.getAuthor().isBot()) {
            return;
        }
        boolean privateMessage = !event.isFromGuild();
        boolean mentioned = event.getMessage().getMentions()
                .isMentioned(event.getJDA().getSelfUser(), Message.MentionType.USER);
        if (!privateMessage && !mentioned) {
            return;
        }
        String userId = event.getAuthor().getId();
        String question = cleanMentions(event.getMessage().getContentRaw());
        event.getChannel().sendTyping().queue();
        executor.submit(() -> {
            for (String part : split(reply(userId, question))) {
                event.getMessage().reply(part).queue();
            }
        });
    }

    String reply(String userId, String question) {
        if (question.isBlank()) {
            return HELP;
        }
        try {
            return agentClient.chat("discord-" + userId, question);
        }
        catch (RuntimeException e) {
            log.error("Agent error for Discord user {}", userId, e);
            return ERROR;
        }
    }

    static String cleanMentions(String content) {
        return MENTION.matcher(content).replaceAll("").trim();
    }

    static List<String> split(String text) {
        if (text == null || text.isBlank()) {
            return List.of(ERROR);
        }
        List<String> parts = new ArrayList<>();
        for (int start = 0; start < text.length(); start += Message.MAX_CONTENT_LENGTH) {
            parts.add(text.substring(start, Math.min(text.length(), start + Message.MAX_CONTENT_LENGTH)));
        }
        return parts;
    }

    @Override
    public void destroy() {
        executor.shutdown();
        if (jda != null) {
            jda.shutdown();
        }
    }
}
