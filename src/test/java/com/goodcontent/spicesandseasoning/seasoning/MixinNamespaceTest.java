package com.goodcontent.spicesandseasoning.seasoning;

import org.junit.jupiter.api.Test;

final class MixinNamespaceTest {
    @Test void runtimeSupportClassesAreOutsideConfiguredMixinNamespaces() throws Exception { MixinNamespaceMain.runAll(); }
}
