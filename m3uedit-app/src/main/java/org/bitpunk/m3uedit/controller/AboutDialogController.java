package org.bitpunk.m3uedit.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Hyperlink;
import javafx.scene.text.Text;
import org.bitpunk.m3uedit.i18n.Messages;
import org.bitpunk.m3uedit.util.AppVersion;
import org.bitpunk.m3uedit.util.WebBrowser;

import java.net.URL;
import java.util.ResourceBundle;

public class AboutDialogController<T> extends AbstractDialogController<T> {

    public static final String FXML_ABOUT_DIALOG = "fxml/AboutDialog.fxml";
    public static final String LICENSE_URL = "https://opensource.org/license/mit/";

    public AboutDialogController() {
        super(FXML_ABOUT_DIALOG, Messages.get("about.title"));
    }

    @FXML
    private Text versionText;
    @FXML
    private Text buildTimeText;
    @FXML
    private Hyperlink licenseLink;

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        versionText.setText(Messages.get("about.version", AppVersion.version()));
        buildTimeText.setText(Messages.get("about.buildTime", AppVersion.buildTime()));
    }

    @FXML
    private void handleLicenseAction() {
        WebBrowser.open(LICENSE_URL);
    }

    Text versionText() {
        return versionText;
    }

    Hyperlink licenseLink() {
        return licenseLink;
    }
}
