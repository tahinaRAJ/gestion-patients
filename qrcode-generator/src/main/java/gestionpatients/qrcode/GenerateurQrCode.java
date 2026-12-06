package gestionpatients.qrcode;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Duration;
import java.util.Map;
import java.util.Properties;

import javax.imageio.ImageIO;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

/**
 * Programme autonome (independant de Tomcat) :
 *   1. appelle l'endpoint getAll de l'application (api.url) ;
 *   2. pour chaque patient, genere un QR code contenant l'URL de sa fiche (fiche.url + id) ;
 *   3. l'enregistre dans ${repertoire}/patient/{id}/qrcode/{id}-qrcode.jpeg,
 *      repertoire servi par le VirtualHost Apache du CDN.
 *
 * Lancement : java -jar target/qrcode-generator.jar
 * Parametres (qrcode.properties) remplacables par -Dcle=valeur.
 */
public class GenerateurQrCode {

    private final String apiUrl;
    private final String ficheUrl;
    private final Path repertoire;
    private final int taille;

    public GenerateurQrCode(String apiUrl, String ficheUrl, Path repertoire, int taille) {
        this.apiUrl = apiUrl;
        this.ficheUrl = ficheUrl;
        this.repertoire = repertoire;
        this.taille = taille;
    }

    public static void main(String[] args) throws Exception {
        Properties config = chargerConfig();
        GenerateurQrCode generateur = new GenerateurQrCode(
                config.getProperty("api.url"),
                config.getProperty("fiche.url"),
                Path.of(config.getProperty("repertoire")),
                Integer.parseInt(config.getProperty("taille")));
        int nb = generateur.genererTout();
        System.out.println(nb + " QR code(s) genere(s) dans " + generateur.repertoire);
    }

    /** Genere le QR code de chaque patient renvoye par l'API. Renvoie le nombre de fichiers ecrits. */
    public int genererTout() throws IOException, InterruptedException, WriterException {
        JsonNode patients = recupererPatients();
        int nb = 0;
        for (JsonNode patient : patients) {
            long id = patient.get("id").asLong();
            Path fichier = generer(id);
            System.out.println("  patient " + id + " -> " + fichier);
            nb++;
        }
        return nb;
    }

    /** Appel GET de l'endpoint getAll : tableau JSON de patients. */
    private JsonNode recupererPatients() throws IOException, InterruptedException {
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        HttpRequest requete = HttpRequest.newBuilder(URI.create(apiUrl))
                .header("Accept", "application/json")
                .GET()
                .build();
        HttpResponse<String> reponse = client.send(requete, HttpResponse.BodyHandlers.ofString());
        if (reponse.statusCode() != 200) {
            throw new IOException("L'API " + apiUrl + " a repondu " + reponse.statusCode());
        }
        JsonNode json = new ObjectMapper().readTree(reponse.body());
        if (!json.isArray()) {
            throw new IOException("Reponse inattendue de " + apiUrl + " (tableau JSON attendu)");
        }
        return json;
    }

    /** Ecrit ${repertoire}/patient/{id}/qrcode/{id}-qrcode.jpeg (remplace l'ancien s'il existe). */
    public Path generer(long id) throws IOException, WriterException {
        Path dossier = repertoire.resolve("patient").resolve(String.valueOf(id)).resolve("qrcode");
        Files.createDirectories(dossier);
        Path fichier = dossier.resolve(id + "-qrcode.jpeg");

        BufferedImage image = dessiner(ficheUrl + id);
        if (!ImageIO.write(image, "jpeg", fichier.toFile())) {
            throw new IOException("Aucun encodeur JPEG disponible");
        }
        rendreLisibleParApache(fichier);
        return fichier;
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

    /** qrcode.properties du jar, puis les -Dcle=valeur passes au lancement. */
    private static Properties chargerConfig() throws IOException {
        Properties config = new Properties();
        try (InputStream in = GenerateurQrCode.class.getResourceAsStream("/qrcode.properties")) {
            config.load(in);
        }
        for (String cle : config.stringPropertyNames()) {
            String valeur = System.getProperty(cle);
            if (valeur != null && !valeur.isBlank()) {
                config.setProperty(cle, valeur);
            }
        }
        return config;
    }
}
