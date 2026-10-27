package com.bettercontent.betterspicyfarmers.inference;

import java.util.*;
import com.bettercontent.betterspicyfarmers.inference.RecipeInference.*;

/** Tests the actual immutable production status/publication model without loading Minecraft. */
public final class InferenceStatusMain {
    private static int assertions;
    private static void check(boolean value,String message) { assertions++; if(!value) throw new AssertionError(message); }
    private static void immutable(Runnable action) {
        boolean rejected=false; try { action.run(); } catch(UnsupportedOperationException expected) { rejected=true; }
        check(rejected,"immutable published snapshot");
    }
    public static void runAll() {
        assertions=0;
        List<ResultFailure> failures=new ArrayList<>();
        List<String> diagnostics=new ArrayList<>();
        for(int i=79;i>=0;i--) failures.add(new ResultFailure(String.format(Locale.ROOT,"foreign:recipe_%03d",i),"foreign.ExactResultException"));
        for(int i=1999;i>=0;i--) diagnostics.add("foreign:unsupported_"+i);
        Status failed=new Status(true,4000,1300,3900,12,0,failures,diagnostics);
        failures.clear(); diagnostics.clear();
        check(failed.resultFailures().size()==80 && failed.diagnostics().size()==2000,"full diagnostic identities retained, not caller-owned");
        check(failed.displayedFailures().size()==32,"bounded operator failure display");
        check(failed.displayedFailures().get(0).recipeId().equals("foreign:recipe_000"),"sorted first exact ID");
        check(failed.displayedFailures().get(31).recipeId().equals("foreign:recipe_031"),"sorted32nd exact ID");
        String summary=failed.operatorSummary();
        check(summary.contains("DISABLED (conservative fail-closed)") && summary.contains("canonical roots/preparations and explicit sauce doses remain available"),"unavailable semantics explicit");
        check(summary.contains("recipes=4000") && summary.contains("supported=1300") && summary.contains("routes=3900") && summary.contains("positiveDerivedCulinary=0"),"actual diagnostic counts rendered");
        check(summary.contains("foreign:recipe_031 [foreign.ExactResultException]") && !summary.contains("foreign:recipe_032"),"exact ID/classes bounded not guessed");
        check(summary.contains("48 further failure identities retained") && !summary.contains("unsupported_"),"omission count, no thousand-ID unsupported dump");
        immutable(() -> failed.resultFailures().clear()); immutable(() -> failed.displayedFailures().clear()); immutable(() -> failed.diagnostics().clear());
        List<ResultFailure> shuffled=new ArrayList<>(failed.resultFailures());
        for(int seed=0;seed<100;seed++) {
            Collections.shuffle(shuffled,new Random(seed));
            check(summary.equals(new Status(true,4000,1300,3900,12,0,shuffled,failed.diagnostics()).operatorSummary()),"deterministic failure summary");
        }
        Object manager=new Object(),recipeA=new Object(),recipeB=new Object();
        ReloadIdentity identity=new ReloadIdentity(manager,List.of(recipeA,recipeB),Map.of("canonical:root",1D));
        Snapshot empty=Snapshot.empty();
        Snapshot first=Snapshot.capture(Map.of("canonical:root",1D),failed,identity,empty);
        check(first.shouldReportFailureAfter(empty),"first failed reload emits one error");
        Snapshot duplicate=Snapshot.capture(first.units(),failed,new ReloadIdentity(manager,List.of(recipeA,recipeB),Map.of("canonical:root",1D)),first);
        check(!duplicate.shouldReportFailureAfter(first),"duplicate startup/sync/profile callbacks emit no repeated error");
        Status healthy=new Status(false,4000,1300,3900,42,30,List.of(),List.of());
        Snapshot transientHealthy=Snapshot.capture(Map.of("derived:food",.5),healthy,identity,duplicate);
        check(!transientHealthy.shouldReportFailureAfter(duplicate),"healthy evaluation emits no error");
        Snapshot sameBatchFailsAgain=Snapshot.capture(first.units(),failed,identity,transientHealthy);
        check(!sameBatchFailsAgain.shouldReportFailureAfter(transientHealthy),"one error even for transient result behavior within same batch");
        ReloadIdentity reloaded=new ReloadIdentity(manager,List.of(new Object(),new Object()),Map.of("canonical:root",1D));
        Snapshot second=Snapshot.capture(first.units(),failed,reloaded,duplicate);
        check(second.shouldReportFailureAfter(duplicate),"new actual recipe instances count as next reload");
        ReloadIdentity profileReload=new ReloadIdentity(manager,List.of(recipeA,recipeB),Map.of("canonical:root",2D));
        Snapshot profile=Snapshot.capture(Map.of("canonical:root",2D),failed,profileReload,first);
        check(profile.shouldReportFailureAfter(first),"new anchor-potency profile gets one new summary");
        check(!new ReloadIdentity(new Object(),List.of(recipeA,recipeB),identity.anchors()).sameReload(identity),"new manager independent");
        check(!new ReloadIdentity(manager,List.of(recipeB,recipeA),identity.anchors()).sameReload(identity),"identity vectors compare actual references, caller sorts recipe IDs");
        immutable(() -> first.units().put("unsafe:food",1D)); immutable(() -> identity.anchors().clear()); immutable(() -> identity.recipeIdentities().clear());
        check(first.status()==failed && first.units().get("canonical:root")==1D,"cache and typed status share one publication object");
        Snapshot client=Snapshot.capture(Map.of("client:food",.25),healthy,new ReloadIdentity(new Object(),List.of(),Map.of()),Snapshot.empty());
        check(client.status().positiveDerivedCulinaryCount()==30 && first.status().derivedDisabled(),"independent side snapshots");
        check(!first.units().containsKey("client:food") && !client.units().containsKey("canonical:root"),"client cannot overwrite server cache");
        System.out.println("Inference production status suite PASS assertions="+assertions);
    }
    public static void main(String[] args) { runAll(); }
}
