package com.bettercontent.betterspicyfarmers.seasoning;

import org.junit.jupiter.api.Test;

final class PieMixinMappingTest {
    @Test void compiledVanillaOverrideSelectorRemapsButFarmersDelightInvocationDoesNot() throws Exception {
        PieMixinMappingMain.verifyCompiledSelector();
    }
}
