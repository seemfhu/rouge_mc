"""Offline API fixtures for EncoreAccess. Run after tools/signatures.py, never package."""
from pathlib import Path
import sys

root = Path(sys.argv[1]) if len(sys.argv) > 1 else Path(__file__).resolve().parents[1] / 'build/signatures'


def add(name, marker, members):
    path = root / (name.replace('.', '/') + '.java')
    package, cls = name.rsplit('.', 1)
    if path.exists():
        src = path.read_text(encoding='utf8')
    else:
        path.parent.mkdir(parents=True, exist_ok=True)
        src = f'package {package};\npublic class {cls} {{ }}\n'
    if marker not in src:
        start, end = src.rsplit('}', 1)
        path.write_text(start + '\n    ' + members + '\n}' + end, encoding='utf8')


world = 'net.minecraft.world.'
level = world + 'level.'
add(level + 'border.WorldBorder', 'm_61937_',
    'public boolean m_61937_(net.minecraft.core.BlockPos p){return true;}')
add(level + 'levelgen.Heightmap', 'MOTION_BLOCKING_NO_LEAVES',
    'public enum Types { MOTION_BLOCKING_NO_LEAVES }')
add(level + 'Level', 'm_6857_', '''public net.minecraft.world.level.border.WorldBorder m_6857_(){
        return new net.minecraft.world.level.border.WorldBorder();
    }''')
add(level + 'Level', 'm_6924_', '''public int m_6924_(
        net.minecraft.world.level.levelgen.Heightmap.Types t,int x,int z){return 64;}''')
add(level + 'Level', 'm_45772_', 'public boolean m_45772_(net.minecraft.world.phys.AABB b){return true;}')
add(level + 'Level', 'm_46855_', 'public boolean m_46855_(net.minecraft.world.phys.AABB b){return false;}')
add(world + 'entity.EntityType', 'f_20532_', 'public static final EntityType f_20532_=new EntityType();')
add(world + 'entity.EntityType', 'm_20630_',
    'public boolean m_20630_(net.minecraft.world.level.block.state.BlockState s){return false;}')
add(world + 'entity.Entity', 'm_20160_', 'public boolean m_20160_(){return false;}')
add(world + 'entity.LivingEntity', 'm_5803_', 'public boolean m_5803_(){return false;}')
add('net.minecraft.server.MinecraftServer', 'm_129785_',
    'public Iterable<ServerLevel> m_129785_(){return java.util.List.of();}')
add('net.minecraftforge.event.entity.player.PlayerEvent', 'PlayerLoggedInEvent',
    'public static class PlayerLoggedInEvent extends PlayerEvent{}')
add('net.minecraftforge.event.entity.EntityJoinLevelEvent', 'getLevel(',
    'public net.minecraft.world.level.Level getLevel(){return getEntity().m_9236_();}')

# Keep a box's lower face so the test world can model a real floor and blocked returns.
box = root / 'net/minecraft/world/phys/AABB.java'
src = box.read_text(encoding='utf8')
if 'testMinY' not in src:
    ctor = 'public AABB(double x,double y,double z,double a,double b,double c){}'
    assert ctor in src
    box.write_text(src.replace(ctor, 'public final double testMinY; ' + ctor[:-1] + 'testMinY=y;}'),
                   encoding='utf8')
