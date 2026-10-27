package com.bettercontent.betterspicyfarmers.seasoning;

import org.junit.jupiter.api.Test;

final class MixinNamespaceTest {
    @Test void runtimeSupportClassesAreOutsideConfiguredMixinNamespaces() throws Exception { MixinNamespaceMain.runAll(); }
}
