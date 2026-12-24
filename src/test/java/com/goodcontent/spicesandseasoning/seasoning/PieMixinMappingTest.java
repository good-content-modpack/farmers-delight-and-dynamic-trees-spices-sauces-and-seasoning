package com.goodcontent.spicesandseasoning.seasoning;

import org.junit.jupiter.api.Test;

final class PieMixinMappingTest {
    @Test void compiledVanillaOverrideSelectorRemapsButFarmersDelightInvocationDoesNot() throws Exception {
        PieMixinMappingMain.verifyCompiledSelector();
    }
}
