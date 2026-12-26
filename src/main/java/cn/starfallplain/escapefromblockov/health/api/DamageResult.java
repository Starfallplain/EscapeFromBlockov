package cn.starfallplain.escapefromblockov.health.api;

import cn.starfallplain.escapefromblockov.health.BodyPart;

/**
 * 对单个部位直接造成伤害的结算结果。
 *
 * @param part            受击部位
 * @param requestedDamage 调用方请求的伤害量
 * @param hpLost          该部位实际扣除的血量（不超过受击前剩余血量）
 * @param spillToThorax   该部位归零后按溢出倍率计算并作用于胸部的溢出伤害
 * @param lethal          本次伤害是否导致玩家死亡
 */
public record DamageResult(BodyPart part, float requestedDamage, float hpLost, float spillToThorax, boolean lethal) {
}
