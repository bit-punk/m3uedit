package org.bitpunk.m3uedit.controller;

import javafx.application.Platform;
import javafx.scene.control.Hyperlink;
import org.bitpunk.m3uedit.i18n.Messages;
import org.bitpunk.m3uedit.util.AppVersion;
import org.bitpunk.m3uedit.util.WebBrowser;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;

class AboutDialogControllerTest {

    @BeforeAll
    static void initToolkit() {
        try {
            Platform.startup(() -> {});
        } catch (IllegalStateException ignored) {
            // Platform already started
        }
    }

    @Test
    void testTheVersionOfTheBuildIsShown() throws Exception {
        CompletableFuture<String> text = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                text.complete(new AboutDialogController<>().versionText().getText());
            } catch (Throwable t) {
                text.completeExceptionally(t);
            }
        });

        // the resources are filtered by Maven, the version of the pom.xml is shown
        assertThat(text.get(10, TimeUnit.SECONDS)).isEqualTo("version: " + AppVersion.version())
                .doesNotContain("${").doesNotContain("unknown");
    }

    @Test
    void testClickingTheLicenseLinkOpensTheLicenseInTheBrowser() throws Exception {
        CompletableFuture<String> openedUrl = new CompletableFuture<>();
        WebBrowser.use(openedUrl::complete);
        try {
            CompletableFuture<String> linkText = new CompletableFuture<>();
            Platform.runLater(() -> {
                try {
                    Hyperlink licenseLink = new AboutDialogController<>().licenseLink();
                    linkText.complete(licenseLink.getText());
                    licenseLink.fire();
                } catch (Throwable t) {
                    linkText.completeExceptionally(t);
                }
            });

            assertThat(linkText.get(10, TimeUnit.SECONDS)).isEqualTo(Messages.get("about.license"));
            assertThat(openedUrl.get(10, TimeUnit.SECONDS)).isEqualTo(AboutDialogController.LICENSE_URL);
        } finally {
            WebBrowser.use((Consumer<String>) null);
        }
    }
}
