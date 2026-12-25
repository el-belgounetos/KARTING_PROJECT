package fr.eb.tournament.config;

import org.springframework.boot.diagnostics.AbstractFailureAnalyzer;
import org.springframework.boot.diagnostics.FailureAnalysis;

/**
 * Replaces the startup stack trace with the steps the organiser has to follow.
 * Registered in META-INF/spring.factories.
 */
public class AdminPasswordFailureAnalyzer extends AbstractFailureAnalyzer<AdminPasswordException> {

    static final String ACTION = """
            Choisissez un mot de passe d'administration puis relancez :
              - avec START.bat : il est demandé au lancement ;
              - avec Docker : copiez .env.example en .env et remplissez ADMIN_PASSWORD ;
              - à la main, sous PowerShell : $env:ADMIN_PASSWORD = "votre mot de passe"
            Il sera demandé sur le site pour saisir les scores et gérer les joueurs.""";

    @Override
    protected FailureAnalysis analyze(Throwable rootFailure, AdminPasswordException cause) {
        return new FailureAnalysis(cause.getMessage(), ACTION, cause);
    }
}
