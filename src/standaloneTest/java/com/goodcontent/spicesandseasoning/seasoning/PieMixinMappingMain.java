package com.goodcontent.spicesandseasoning.seasoning;

import com.google.gson.*;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.*;
import java.nio.file.*;
import java.util.*;
import java.util.jar.JarFile;

/** No game launch: check the actual pinned dev/SRG FD bytecode and AP-generated refmap. */
public final class PieMixinMappingMain {
    private static final String PIE="vectorwing/farmersdelight/common/block/PieBlock";
    private static final String MIXIN="com/goodcontent/spicesandseasoning/seasoning/mixin/PieMixin";
    public static final String USE="use(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/InteractionResult;";
    private static int assertions;
    private static void check(boolean value,String description) { assertions++; if(!value) throw new AssertionError(description); }
    private static ClassNode node(byte[] bytes) { ClassNode result=new ClassNode(); new ClassReader(bytes).accept(result,0); return result; }
    private static ClassNode fromJar(Path jar,String name) throws Exception {
        try(JarFile input=new JarFile(jar.toFile())) { return node(input.getInputStream(input.getJarEntry(name+".class")).readAllBytes()); }
    }
    private static boolean has(ClassNode owner,String name,String descriptor) { return owner.methods.stream().anyMatch(method -> method.name.equals(name) && method.desc.equals(descriptor)); }
    private static Object property(AnnotationNode annotation,String key) {
        for(int i=0;i<annotation.values.size();i+=2) if(annotation.values.get(i).equals(key)) return annotation.values.get(i+1); return null;
    }
    private static void selector(ClassNode mixin) {
        for(var entry:Map.of("spicy$completedScope","consumeBite","spicy$cutScope","cutSlice").entrySet()) {
            MethodNode scope=mixin.methods.stream().filter(method -> method.name.equals(entry.getKey())).findFirst().orElseThrow(() -> new AssertionError("Missing pre-mutation scope: "+entry.getKey()));
            AnnotationNode redirect=scope.visibleAnnotations.stream().filter(annotation -> annotation.desc.endsWith("/Redirect;")).findFirst().orElseThrow();
            check(Boolean.TRUE.equals(property(redirect,"remap")),"MC override selector must explicitly remap even on a remap=false FD mixin");
            check(((List<?>)property(redirect,"method")).equals(List.of(USE)),"Overridden MC method uses exact descriptor, not a loose name");
            AnnotationNode at=(AnnotationNode)property(redirect,"at");
            check(Boolean.FALSE.equals(property(at,"remap")),"FD-owned invocation remains unmapped");
            check(property(at,"target").toString().contains(";"+entry.getValue()+"("),"Exact FD-owned invocation retained");
            int preview=-1,scopeCall=-1,index=0;
            for(var instruction:scope.instructions) {
                if(instruction instanceof MethodInsnNode call) {
                    if(call.owner.endsWith("/PlacedFoodAdapters") && call.name.equals("preview")) preview=index;
                    if(call.owner.endsWith("/ServingContext") && call.name.equals("call")) scopeCall=index;
                    check(!call.owner.endsWith("/SpiceRuntime") && !call.owner.contains("/diet/"),"scope wrapper does not directly charge HP or award Diet");
                }
                index++;
            }
            check(preview>=0 && scopeCall>preview,"actual wrapper captures portion before entering native transaction, with finally-owned scoped call");
        }
        MethodNode getter=mixin.methods.stream().filter(method -> method.name.equals("spicy$cutSlice")).findFirst().orElseThrow();
        boolean captured=false;
        for(var instruction:getter.instructions) if(instruction instanceof MethodInsnNode call && call.owner.endsWith("/ServingContext") && call.name.equals("currentOrGet") && call.desc.startsWith("(Ljava/util/function/Supplier;)")) captured=true;
        check(captured,"late native final-slice lookup uses captured pre-removal portion");
    }
    /** Portable ordinary JUnit gate; reads real compiled metadata, never initializes Minecraft. */
    public static void verifyCompiledSelector() throws Exception {
        assertions=0;
        try(var input=PieMixinMappingMain.class.getClassLoader().getResourceAsStream(MIXIN+".class")) {
            check(input!=null,"actual production PieMixin class metadata present"); selector(node(input.readAllBytes()));
        }
    }
    public static void main(String[] args) throws Exception {
        if(args.length!=4) throw new IllegalArgumentException("mappedFD rawExactClientFD compiledClasses generatedRefmap");
        ClassNode mapped=fromJar(Path.of(args[0]),PIE), raw=fromJar(Path.of(args[1]),PIE);
        String descriptor=USE.substring(3);
        check(has(mapped,"use",descriptor),"Pinned official FD declares use with exact descriptor");
        check(!has(raw,"use",descriptor),"Actual shipped client FD does NOT declare named use");
        check(has(raw,"m_6227_",descriptor),"Actual shipped client FD declares inherited MC override m_6227_");
        for(var target:List.of(mapped,raw)) {
            MethodNode use=target.methods.stream().filter(method -> method.name.equals(target==mapped ? "use" : "m_6227_") && method.desc.equals(descriptor)).findFirst().orElseThrow();
            int cuts=0;
            for(var instruction:use.instructions) if(instruction instanceof MethodInsnNode call && call.owner.equals(PIE) && call.name.equals("cutSlice")) cuts++;
            check(cuts==2,"both actual pinned FD knife call sites use the scoped redirect target");
        }
        MethodNode cut=mapped.methods.stream().filter(method -> method.name.equals("cutSlice")).findFirst().orElseThrow();
        int removal=-1,getSlice=-1,index=0;
        for(var instruction:cut.instructions) {
            if(instruction instanceof MethodInsnNode call) {
                if(call.owner.equals("net/minecraft/world/level/Level") && call.name.equals("removeBlock")) removal=index;
                if(call.owner.equals(PIE) && call.name.equals("getPieSliceItem")) getSlice=index;
            }
            index++;
        }
        check(removal>=0 && getSlice>removal,"actual pinned native final-slice request occurs AFTER ledger-clearing block removal");
        selector(node(Files.readAllBytes(Path.of(args[2]).resolve(MIXIN+".class"))));
        JsonObject refmap=new Gson().fromJson(Files.readString(Path.of(args[3])),JsonObject.class);
        for(JsonObject mappings:List.of(refmap.getAsJsonObject("mappings"),refmap.getAsJsonObject("data").getAsJsonObject("searge"))) {
            check(mappings.has(MIXIN) && mappings.getAsJsonObject(MIXIN).has(USE),"Generated production refmap contains exact Pie use selector");
            String target=mappings.getAsJsonObject(MIXIN).get(USE).getAsString();
            check(target.endsWith(";m_6227_"+descriptor),"Generated selector resolves exact shipped m_6227_ signature");
            check(target.startsWith("L"+PIE+";"),"Refmap keeps actual FD override owner");
        }
        System.out.println("Pinned Pie override mapping PASS assertions="+assertions);
    }
}
