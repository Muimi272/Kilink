package club.muimi.kilink.util;

import club.muimi.kilink.config.LinkConfig;
import org.springframework.stereotype.Component;

import java.util.concurrent.ThreadLocalRandom;

@Component
public class RandomShortCodeUtil {
    private final LinkConfig linkConfig;

    public RandomShortCodeUtil(LinkConfig linkConfig) {
        this.linkConfig = linkConfig;
    }

    public String generate() {
        char[] chars = linkConfig.getPool().toCharArray();
        int poolSize = chars.length;
        int codeLength = linkConfig.getLength();
        char[] result = new char[codeLength];
        for (int i = 0; i < codeLength; i++) {
            result[i] = chars[ThreadLocalRandom.current().nextInt(poolSize)];
        }
        return new String(result);
    }
}
