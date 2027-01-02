package dev.litmus.airship.fabric.entity;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.*;
import net.minecraft.world.level.block.state.BlockState;

/** Keep job claims local to the active run. Never put storage positions in a villager brain. */
public final class ShipVillagers {
    private ShipVillagers() {}

    static VillagerProfession profession(BlockState state) {
        var poi = PoiTypes.forState(state);
        if (poi.isEmpty()) return null;
        for (var job : BuiltInRegistries.VILLAGER_PROFESSION)
            if (job!=VillagerProfession.NONE && job!=VillagerProfession.NITWIT
                    && job.heldJobSite().test(poi.get())) return job;
        return null;
    }

    public static boolean working(Villager villager) {
        var m = ((ShipPlayerMovement.Holder)villager).airship$getMovement();
        return m!=null && m.supported() && m.navigation!=null && m.navigation.job!=null;
    }

    private static boolean reachable(ShipPlayerMovement movement,BlockPos from,BlockPos job) {
        return from.distManhattan(job)==1 || !ShipMobNavigation.route(movement.deck(),from,job,true).isEmpty();
    }

    static void update(Map<Mob,ShipPlayerMovement> mobs,ServerLevel level) {
        if (level.getGameTime()%20!=0) return;
        var workers = new ArrayList<Villager>();
        mobs.forEach((mob,m) -> {
            if (!(mob instanceof Villager v)) return;
            if (v.isBaby() || v.isNoAi() || !m.supported()
                    || v.getBrain().hasMemoryValue(MemoryModuleType.JOB_SITE)
                    || v.getVillagerData().getProfession()==VillagerProfession.NITWIT) m.navigation.job=null;
            else workers.add(v);
        });
        if (workers.isEmpty()) return;
        var blocks = mobs.get(workers.get(0)).deck().blocks();
        var sites = new LinkedHashMap<BlockPos,VillagerProfession>();
        for (var p : BlockPos.betweenClosed(-8,0,-8,7,3,7)) {
            var job = profession(blocks.get(p.getX(),p.getY(),p.getZ()));
            if (job!=null) sites.put(p.immutable(),job);
        }
        workers.sort(Comparator.comparing(v -> mobs.get(v).navigation.job==null));
        long time = level.getDayTime()%24000;
        boolean hours = time>=2000 && time<9000;
        for (var v : workers) {
            var m = mobs.get(v);
            var here = ShipMobNavigation.cell(m.pose(),v);
            var data = v.getVillagerData();
            var role = data.getProfession();
            var site = m.navigation.job;
            if (site==null || !sites.containsKey(site) || role!=VillagerProfession.NONE && role!=sites.get(site)
                    || !reachable(m,here,site)) {
                site = !hours ? null : sites.entrySet().stream()
                        .filter(e -> role==VillagerProfession.NONE || role==e.getValue())
                        .map(Map.Entry::getKey).filter(p -> reachable(m,here,p))
                        .min(Comparator.comparingInt(here::distManhattan)).orElse(null);
                m.navigation.job = site;
            }
            if (site==null) continue;
            var profession = sites.remove(site);
            if (!hours || here.distManhattan(site)!=1 || v.isTrading()) continue;
            if (role==VillagerProfession.NONE) {
                v.setVillagerData(data.setProfession(profession));
                v.refreshBrain(level);
                level.broadcastEntityEvent(v,(byte)14);
            }
            if (v.shouldRestock()) {
                v.restock();
                v.playWorkSound();
            }
        }
    }
}
