package gestionpatients.service;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Comparator;
import java.util.Map;
import java.util.stream.Stream;

import javax.imageio.ImageIO;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

/**
 * QR code d'un patient, ecrit dans le repertoire du CDN Apache :
 *   ${qrcode.repertoire}/patient/{id}/qrcode/{id}-qrcode.jpeg
 * Il contient l'URL de la fiche du patient (${qrcode.fiche-url}{id}).
 *
 * Meme format que le programme autonome qrcode-generator, qui sert a tout regenerer.
 */
@Service
public class QrCodeService {

    private final Path repertoire;
    private final String ficheUrl;
    private final int taille;

    public QrCodeService(@Value("${qrcode.repertoire}") String repertoire,
            @Value("${qrcode.fiche-url}") String ficheUrl,
            @Value("${qrcode.taille}") int taille) {
        this.repertoire = Path.of(repertoire);
        this.ficheUrl = ficheUrl;
        this.taille = taille;
    }

    /** Ecrit (ou remplace) le QR code du patient et renvoie le chemin du fichier. */
    public Path generer(long id) throws IOException, WriterException {
        Path dossier = dossierQrCode(id);
        Files.createDirectories(dossier);
        Path fichier = dossier.resolve(id + "-qrcode.jpeg");
        if (!ImageIO.write(dessiner(ficheUrl + id), "jpeg", fichier.toFile())) {
            throw new IOException("Aucun encodeur JPEG disponible");
        }
        rendreLisibleParApache(fichier);
        return fichier;
    }

    /** Supprime ${repertoire}/patient/{id}/ (QR code compris). */
    public void supprimer(long id) throws IOException {
        Path dossierPatient = repertoire.resolve("patient").resolve(String.valueOf(id));
        if (!Files.exists(dossierPatient)) {
            return;
        }
        try (Stream<Path> chemins = Files.walk(dossierPatient)) {
            for (Path p : chemins.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(p);
            }
        }
    }

    private Path dossierQrCode(long id) {
        return repertoire.resolve("patient").resolve(String.valueOf(id)).resolve("qrcode");
    }

    /**
     * Apache (www-data) doit pouvoir lire le fichier et traverser les dossiers patient/{id}/qrcode,
     * quel que soit l'umask du processus (Tomcat cree en rw-r----- par defaut).
     */
    private void rendreLisibleParApache(Path fichier) throws IOException {
        Files.setPosixFilePermissions(fichier, PosixFilePermissions.fromString("rw-r--r--"));
        for (Path d = fichier.getParent(); d != null && d.startsWith(repertoire) && !d.equals(repertoire); d = d.getParent()) {
            Files.setPosixFilePermissions(d, PosixFilePermissions.fromString("rwxr-xr-x"));
        }
    }

    /** Image RGB noir sur blanc (le JPEG ne supporte pas les images 1 bit). */
    private BufferedImage dessiner(String contenu) throws WriterException {
        Map<EncodeHintType, Object> options = Map.of(
                EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M,
                EncodeHintType.CHARACTER_SET, "UTF-8",
                EncodeHintType.MARGIN, 2);
        BitMatrix matrice = new QRCodeWriter().encode(contenu, BarcodeFormat.QR_CODE, taille, taille, options);

        BufferedImage image = new BufferedImage(matrice.getWidth(), matrice.getHeight(), BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < matrice.getWidth(); x++) {
            for (int y = 0; y < matrice.getHeight(); y++) {
                image.setRGB(x, y, matrice.get(x, y) ? 0x000000 : 0xFFFFFF);
            }
        }
        return image;
    }
}
