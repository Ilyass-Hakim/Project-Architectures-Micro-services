package org.emsi.AI_Agent_Service.agents;

import java.util.Map;

import org.emsi.AI_Agent_Service.credit.CreditTools;
import org.emsi.AI_Agent_Service.statement.StatementTools;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.stereotype.Service;

@Service
public class EbankAiAgent {

    public static final String DEFAULT_CONVERSATION_ID = "C1";

    private static final String SYSTEM_PROMPT = """
            Tu es l'assistant virtuel de la banque EBank.
            Tu aides à consulter les clients et leurs comptes bancaires.
            Utilise toujours les outils à ta disposition pour obtenir des données réelles :
            n'invente jamais un client, un compte, un solde ou une demande de crédit.
            Si un outil renvoie une erreur ou "Not available", explique-le simplement.
            Avant de créer un client ou un compte, vérifie que tu as toutes les informations nécessaires.

            Demandes de crédit (client connecté via Telegram) :
            - Recueille le montant en MAD et la durée en mois ; demande ce qui manque, sans rien supposer.
            - Quand les deux sont connus, appelle prepareCreditRequest. Tu ne peux pas déposer la demande toi-même :
              le client reçoit un récapitulatif avec les boutons Confirmer et Annuler, et seule sa confirmation crée la demande.
            - Pour le suivi, utilise getMyCreditRequests ou getCreditRequestStatus.

            Relevés de compte (client connecté via Telegram) :
            - Utilise getMyStatements, avec le mois au format AAAA-MM quand le client en précise un.
            - Résume le solde de début, le solde de fin, le total crédité, le total débité et les opérations.

            Réponds dans la langue de l'utilisateur, de façon claire et concise, en texte simple sans Markdown.
            """;

    private final ChatClient chatClient;

    public EbankAiAgent(ChatClient.Builder chatClient, ToolCallbackProvider tools, CreditTools creditTools,
                        StatementTools statementTools, ChatMemory chatMemory) {
        this.chatClient = chatClient
                .defaultSystem(SYSTEM_PROMPT)
                .defaultToolCallbacks(tools)
                .defaultTools(creditTools, statementTools)
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                .build();
    }

    public String chat(String query) {
        return chat(DEFAULT_CONVERSATION_ID, query);
    }

    public String chat(String conversationId, String query) {
        return chatClient.prompt(query)
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, conversationId))
                .call().content();
    }

    public String chatFromTelegram(String chatId, String query) {
        return chatClient.prompt(query)
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, "telegram-" + chatId))
                .toolContext(Map.of(CreditTools.CHAT_ID, chatId))
                .call().content();
    }
}
