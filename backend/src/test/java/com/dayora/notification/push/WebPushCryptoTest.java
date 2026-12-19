package com.dayora.notification.push;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.util.Arrays;

import static com.dayora.notification.push.WebPushCrypto.b64;
import static com.dayora.notification.push.WebPushCrypto.unb64;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WebPushCryptoTest {

    private static final String RECEIVER =
            "BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4";

    /** The worked example in RFC 8291, section 5 / appendix A. */
    @Test
    void matchesTheRfcExample() {
        KeyPair sender = new KeyPair(
                WebPushCrypto.decodePublic(unb64("BP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A8")),
                WebPushCrypto.decodePrivate(unb64("yfWPiYE-n46HLnH0KqZOF1fJJU3MYrct3AELtAQ-oRw")));
        byte[] out = WebPushCrypto.encrypt("When I grow up, I want to be a watermelon".getBytes(StandardCharsets.UTF_8),
                unb64(RECEIVER), unb64("BTBZMqHH6r4Tts7J_aSIgg"), sender, unb64("DGv6ra1nlYgDCS1FRnbzlw"));
        assertThat(b64(out)).isEqualTo("DGv6ra1nlYgDCS1FRnbzlwAAEABBBP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6"
                + "e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A_yl95bQpu6cVPTpK4Mqgkf1CXztLVBSt2Ks3oZwbuwXPXLWyouBWLVWGNWQexSgSxsj"
                + "_Qulcy4a-fN");
    }

    @Test
    void everyMessageUsesAFreshKeyAndSalt() {
        byte[] auth = unb64("BTBZMqHH6r4Tts7J_aSIgg");
        byte[] a = WebPushCrypto.encrypt(new byte[]{1}, unb64(RECEIVER), auth);
        byte[] b = WebPushCrypto.encrypt(new byte[]{1}, unb64(RECEIVER), auth);
        assertThat(Arrays.equals(a, b)).isFalse();
    }

    @Test
    void rejectsPointsThatAreNotOnTheCurve() {
        byte[] bad = unb64(RECEIVER);
        bad[40] ^= 1;
        assertThatThrownBy(() -> WebPushCrypto.decodePublic(bad)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> WebPushCrypto.decodePublic(new byte[10])).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void onlyKnownPushServicesAreAllowed() {
        assertThat(PushService.allowed("https://fcm.googleapis.com/fcm/send/abc")).isTrue();
        assertThat(PushService.allowed("https://updates.push.services.mozilla.com/wpush/v2/x")).isTrue();
        assertThat(PushService.allowed("https://web.push.apple.com/x")).isTrue();
        for (String bad : new String[]{"http://fcm.googleapis.com/x", "https://localhost/x", "https://169.254.169.254/",
                "https://evil.com/fcm.googleapis.com", "https://fcm.googleapis.com.evil.com/", "https://fcm.googleapis.com:8080/",
                "https://a@fcm.googleapis.com/", "not a url"}) {
            assertThat(PushService.allowed(bad)).as(bad).isFalse();
        }
    }
}
