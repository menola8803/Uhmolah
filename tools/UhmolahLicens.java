// Uhmolah – generator för signerade licensnycklar.
//
// Kräver bara Java 17 eller senare. Körs direkt utan kompilering:
//
//   java UhmolahLicens.java init                 skapar ett nytt nyckelpar (en gång)
//   java UhmolahLicens.java skapa 30 2050        skapar 30 nycklar giltiga t.o.m. 2050-12-31
//   java UhmolahLicens.java kontrollera <nyckel> kontrollerar en nyckel
//
// Den privata nyckeln sparas i "uhmolah-licens-privat.key" i samma mapp.
// Den ska ALDRIG läggas i git eller delas. Den publika nyckeln byggs in i appen.

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Arrays;
import java.util.Base64;

public class UhmolahLicens {

    static final Path PRIVATE_FILE = Path.of("uhmolah-licens-privat.key");
    static final Path PUBLIC_FILE = Path.of("uhmolah-licens-publik.txt");
    static final String PREFIX = "UHM2";
    static final String B32 = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"; // Crockford Base32

    public static void main(String[] args) throws Exception {
        if (args.length == 0) { usage(); return; }
        switch (args[0]) {
            case "init" -> init();
            case "skapa" -> create(args.length > 1 ? Integer.parseInt(args[1]) : 1, args.length > 2 ? Integer.parseInt(args[2]) : 2050);
            case "kontrollera" -> System.out.println(verify(args[1], loadPublic()) ? "Giltig" : "OGILTIG");
            default -> usage();
        }
    }

    static void usage() {
        System.out.println("java UhmolahLicens.java init | skapa <antal> [år] | kontrollera <nyckel>");
    }

    static void init() throws Exception {
        if (Files.exists(PRIVATE_FILE)) {
            System.out.println("Det finns redan en privat nyckel (" + PRIVATE_FILE + "). Ta bort den först om du verkligen vill byta.");
            return;
        }
        KeyPairGenerator g = KeyPairGenerator.getInstance("EC");
        g.initialize(new ECGenParameterSpec("secp256r1"), new SecureRandom());
        KeyPair kp = g.generateKeyPair();
        Files.writeString(PRIVATE_FILE, Base64.getEncoder().encodeToString(kp.getPrivate().getEncoded()) + "\n");
        String pub = Base64.getEncoder().encodeToString(kp.getPublic().getEncoded());
        Files.writeString(PUBLIC_FILE, pub + "\n");
        System.out.println("Privat nyckel sparad i " + PRIVATE_FILE + " – spara den säkert och lägg den aldrig i git.");
        System.out.println("Publik nyckel (byggs in i appen, LicenseKey.PUBLIC_KEY):");
        System.out.println(pub);
    }

    static void create(int count, int year) throws Exception {
        if (year < 2026 || year > 2255) throw new IllegalArgumentException("Året måste vara 2026–2255");
        PrivateKey priv = KeyFactory.getInstance("EC").generatePrivate(
            new PKCS8EncodedKeySpec(Base64.getDecoder().decode(Files.readString(PRIVATE_FILE).trim())));
        SecureRandom rnd = new SecureRandom();
        for (int i = 0; i < count; i++) {
            byte[] payload = new byte[6];
            payload[0] = 2;                       // formatversion
            payload[1] = (byte) (year - 2000);    // giltig t.o.m. 31 december detta år
            byte[] id = new byte[4]; rnd.nextBytes(id);
            System.arraycopy(id, 0, payload, 2, 4);
            Signature s = Signature.getInstance("SHA256withECDSA");
            s.initSign(priv); s.update(payload);
            byte[] raw = derToRaw(s.sign());
            byte[] all = new byte[payload.length + raw.length];
            System.arraycopy(payload, 0, all, 0, payload.length);
            System.arraycopy(raw, 0, all, payload.length, raw.length);
            System.out.println(PREFIX + "-" + group(base32(all)));
        }
    }

    static PublicKey loadPublic() throws Exception {
        return KeyFactory.getInstance("EC").generatePublic(
            new X509EncodedKeySpec(Base64.getDecoder().decode(Files.readString(PUBLIC_FILE).trim())));
    }

    static boolean verify(String key, PublicKey pub) throws Exception {
        String k = key.trim().toUpperCase();
        if (!k.startsWith(PREFIX + "-")) return false;
        byte[] all = unbase32(k.substring(PREFIX.length() + 1));
        if (all == null || all.length != 70) return false;
        Signature s = Signature.getInstance("SHA256withECDSA");
        s.initVerify(pub); s.update(all, 0, 6);
        return s.verify(rawToDer(Arrays.copyOfRange(all, 6, 70)));
    }

    // --- Base32 (Crockford) ---
    static String base32(byte[] data) {
        StringBuilder sb = new StringBuilder(); int buf = 0, bits = 0;
        for (byte b : data) {
            buf = (buf << 8) | (b & 0xFF); bits += 8;
            while (bits >= 5) { sb.append(B32.charAt((buf >> (bits - 5)) & 31)); bits -= 5; }
        }
        if (bits > 0) sb.append(B32.charAt((buf << (5 - bits)) & 31));
        return sb.toString();
    }

    static byte[] unbase32(String text) {
        String t = text.replace("-", "").replace(" ", "").replace('O', '0').replace('I', '1').replace('L', '1');
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream(); int buf = 0, bits = 0;
        for (char c : t.toCharArray()) {
            int v = B32.indexOf(c); if (v < 0) return null;
            buf = (buf << 5) | v; bits += 5;
            if (bits >= 8) { out.write((buf >> (bits - 8)) & 0xFF); bits -= 8; }
        }
        return out.toByteArray();
    }

    static String group(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i += 4) { if (i > 0) sb.append('-'); sb.append(s, i, Math.min(s.length(), i + 4)); }
        return sb.toString();
    }

    // --- ECDSA: DER <-> r||s (32+32 byte) ---
    static byte[] derToRaw(byte[] der) {
        int off = 2; if ((der[1] & 0x80) != 0) off += der[1] & 0x7F;
        int rLen = der[off + 1]; byte[] r = Arrays.copyOfRange(der, off + 2, off + 2 + rLen);
        off = off + 2 + rLen;
        int sLen = der[off + 1]; byte[] s = Arrays.copyOfRange(der, off + 2, off + 2 + sLen);
        byte[] out = new byte[64];
        copyFixed(r, out, 0); copyFixed(s, out, 32);
        return out;
    }

    static void copyFixed(byte[] v, byte[] out, int pos) {
        int start = Math.max(0, v.length - 32);
        int len = v.length - start;
        System.arraycopy(v, start, out, pos + 32 - len, len);
    }

    static byte[] rawToDer(byte[] raw) {
        byte[] r = intBytes(Arrays.copyOfRange(raw, 0, 32)), s = intBytes(Arrays.copyOfRange(raw, 32, 64));
        byte[] out = new byte[6 + r.length + s.length];
        out[0] = 0x30; out[1] = (byte) (4 + r.length + s.length);
        out[2] = 0x02; out[3] = (byte) r.length; System.arraycopy(r, 0, out, 4, r.length);
        out[4 + r.length] = 0x02; out[5 + r.length] = (byte) s.length; System.arraycopy(s, 0, out, 6 + r.length, s.length);
        return out;
    }

    static byte[] intBytes(byte[] v) {
        int i = 0; while (i < v.length - 1 && v[i] == 0) i++;
        byte[] t = Arrays.copyOfRange(v, i, v.length);
        if ((t[0] & 0x80) != 0) { byte[] p = new byte[t.length + 1]; System.arraycopy(t, 0, p, 1, t.length); return p; }
        return t;
    }
}
