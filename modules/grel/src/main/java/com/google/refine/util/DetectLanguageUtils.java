
package com.google.refine.util;

import java.io.IOException;

import com.google.common.base.Optional;
import com.optimaize.langdetect.LanguageDetector;
import com.optimaize.langdetect.LanguageDetectorBuilder;
import com.optimaize.langdetect.i18n.LdLocale;
import com.optimaize.langdetect.ngram.NgramExtractors;
import com.optimaize.langdetect.profiles.LanguageProfileReader;
import com.optimaize.langdetect.text.CommonTextObjectFactories;
import com.optimaize.langdetect.text.TextObjectFactory;

public class DetectLanguageUtils {

    private static final TextObjectFactory TEXT_FACTORY = CommonTextObjectFactories.forDetectingOnLargeText();

    private static LanguageDetector detector;

    private static synchronized LanguageDetector getDetector() throws IOException {
        if (detector == null) {
            detector = LanguageDetectorBuilder.create(NgramExtractors.standard())
                    .withProfiles(new LanguageProfileReader().readAllBuiltIn())
                    .build();
        }
        return detector;
    }

    public static Optional<LdLocale> detect(String text) throws IOException {
        return getDetector().detect(TEXT_FACTORY.forText(text));
    }
}
