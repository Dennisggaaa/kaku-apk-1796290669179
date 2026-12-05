package com.example.vicecity

import kotlin.math.*

enum class VehicleKind(val topSpeed: Float, val acceleration: Float, val grip: Float, val r: Float, val g: Float, val b: Float) {
    MUSCLE(25f, 13f, 0.72f, 0.72f, 0.16f, 0.09f),
    SPORT(31f, 17f, 1.18f, 0.10f, 0.42f, 0.78f),
    SUV(19f, 10f, 1.35f, 0.22f, 0.31f, 0.20f),
    POLICE(23f, 14f, 1.05f, 0.82f, 0.84f, 0.78f)
}

enum class WeaponKind { FIST, PISTOL, SMG, SHOTGUN, RPG }

data class GameCar(
    var x: Float,
    var z: Float,
    var yaw: Float,
    var speed: Float,
    val kind: VehicleKind,
    val police: Boolean = false,
    var routeAxis: Int = 0,
    var routeSign: Float = 1f,
    var sirenPhase: Float = 0f,
    var health: Float = 100f
)

data class GamePedestrian(
    var x: Float,
    var z: Float,
    var yaw: Float,
    var phase: Float,
    var pace: Float,
    var fleeing: Float = 0f,
    var health: Float = 100f
)

data class GameProjectile(
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float,
    var vy: Float,
    var vz: Float,
    var life: Float,
    val explosive: Boolean,
    val fromPolice: Boolean
)

class SandboxSimulation {
    val traffic = mutableListOf<GameCar>()
    val police = mutableListOf<GameCar>()
    val pedestrians = mutableListOf<GamePedestrian>()
    val projectiles = mutableListOf<GameProjectile>()

    var playerX = 0f
        private set
    var playerZ = 0f
        private set
    var playerYaw = 0f
        private set
    var vehicleYaw = 0f
        private set
    var vehicleSpeed = 0f
        private set
    var driving = false
        private set
    var wantedLevel = 0
        private set
    var health = 100f
        private set
    var armor = 35f
        private set
    var money = 1250
        private set
    var weapon = WeaponKind.PISTOL
        private set
    var gameMinutes = 17 * 60 + 35
        private set
    var sirenOn = false
        private set

    private var wantedHeat = 0f
    private var quietTime = 0f
    private var fireCooldown = 0f
    private var elapsed = 0f
    private var dayClock = 0f
    private var playerCar: GameCar? = null
    private var lastPlayerX = 0f
    private var lastPlayerZ = 0f
    private var nextVehicleIndex = 0

    init {
        val palette = VehicleKind.values().filter { it != VehicleKind.POLICE }
        for (i in 0 until 18) {
            val lane = if (i % 2 == 0) -2.65f else 2.65f
            val car = GameCar(lane, -82f + i * 9.4f, if (i % 2 == 0) 0f else Math.PI.toFloat(),
                5f + (i % 4) * 1.3f, palette[i % palette.size], false, 0, if (i % 2 == 0) 1f else -1f)
            traffic.add(car)
        }
        for (i in 0 until 26) {
            val side = if (i % 2 == 0) -1f else 1f
            pedestrians.add(GamePedestrian(side * (5.5f + (i % 3) * 0.7f), -58f + i * 4.6f,
                if (side < 0f) 0f else Math.PI.toFloat(), i * 0.73f, 0.55f + (i % 4) * 0.11f))
        }
    }

    fun setDrivingMode(enabled: Boolean) {
        if (enabled == driving) return
        if (enabled) {
            val nearest = traffic.minByOrNull { distance(it.x, it.z, playerX, playerZ) }
            if (nearest != null && distance(nearest.x, nearest.z, playerX, playerZ) < 7.5f) {
                playerCar = nearest
                traffic.remove(nearest)
                driving = true
                vehicleYaw = nearest.yaw
                vehicleSpeed = nearest.speed
                playerX = nearest.x
                playerZ = nearest.z
            }
        } else {
            val car = playerCar
            if (car != null) {
                car.x = playerX + sin(vehicleYaw + 1.2f) * 2.3f
                car.z = playerZ + cos(vehicleYaw + 1.2f) * 2.3f
                car.yaw = vehicleYaw
                car.speed = 0f
                traffic.add(car)
            }
            playerCar = null
            driving = false
            vehicleSpeed = 0f
        }
    }

    fun toggleVehicle(): Boolean {
        if (driving) setDrivingMode(false) else setDrivingMode(true)
        return driving
    }

    fun spawnNextVehicle() {
        val choices = arrayOf(VehicleKind.MUSCLE, VehicleKind.SPORT, VehicleKind.SUV)
        val kind = choices[nextVehicleIndex % choices.size]
        nextVehicleIndex++
        val car = GameCar(playerX + 3.2f, playerZ + 2.4f, playerYaw, 0f, kind)
        traffic.add(0, car)
    }

    fun upgradeCurrentVehicle(): Boolean {
        val car = playerCar ?: return false
        if (money < 500) return false
        money -= 500
        car.health = (car.health + 25f).coerceAtMost(150f)
        vehicleSpeed = (vehicleSpeed * 1.08f).coerceAtMost(car.kind.topSpeed + 3f)
        return true
    }

    fun cycleWeapon() {
        val all = WeaponKind.values()
        weapon = all[(weapon.ordinal + 1) % all.size]
    }

    fun addWanted(amount: Int = 1) {
        wantedHeat = (wantedHeat + amount * 24f).coerceAtMost(100f)
        wantedLevel = ceil(wantedHeat / 20f).toInt().coerceIn(1, 5)
        quietTime = 0f
    }

    fun fire() {
        if (fireCooldown > 0f) return
        fireCooldown = when (weapon) {
            WeaponKind.FIST -> 0.48f
            WeaponKind.PISTOL -> 0.34f
            WeaponKind.SMG -> 0.12f
            WeaponKind.SHOTGUN -> 0.82f
            WeaponKind.RPG -> 1.25f
        }
        if (weapon == WeaponKind.FIST) {
            val target = pedestrians.minByOrNull { distance(it.x, it.z, playerX, playerZ) }
            if (target != null && distance(target.x, target.z, playerX, playerZ) < 2.8f) {
                target.health -= 22f
                target.fleeing = 9f
                addWanted(1)
            }
            return
        }
        val target = pedestrians.filter { it.health > 0f }
            .minByOrNull { distance(it.x, it.z, playerX, playerZ) }
        val startX = playerX
        val startZ = playerZ
        var dx = -sin(if (driving) vehicleYaw else playerYaw)
        var dz = -cos(if (driving) vehicleYaw else playerYaw)
        if (target != null && distance(target.x, target.z, playerX, playerZ) < 23f) {
            val length = distance(target.x, target.z, playerX, playerZ).coerceAtLeast(0.01f)
            dx = (target.x - playerX) / length
            dz = (target.z - playerZ) / length
        }
        val spread = if (weapon == WeaponKind.SHOTGUN) 0.10f else 0.025f
        val count = if (weapon == WeaponKind.SHOTGUN) 5 else 1
        repeat(count) { index ->
            val offset = (index - (count - 1) * 0.5f) * spread
            val vx = dx * 34f + offset * 9f
            val vz = dz * 34f - offset * 9f
            projectiles.add(GameProjectile(startX, 1.35f, startZ, vx, 0f, vz, 1.6f, weapon == WeaponKind.RPG, false))
        }
        addWanted(if (weapon == WeaponKind.RPG) 2 else 1)
    }

    fun honk() {
        if (driving) addWanted(0)
    }

    fun update(dtRaw: Float, moveX: Float, moveY: Float) {
        val dt = dtRaw.coerceIn(0f, 0.05f)
        elapsed += dt
        dayClock += dt
        gameMinutes = (17 * 60 + 35 + (dayClock * 1.4f).toInt()) % 1440
        fireCooldown = (fireCooldown - dt).coerceAtLeast(0f)

        if (driving) {
            val car = playerCar
            val acceleration = if (car?.kind == VehicleKind.SPORT) 18f else if (car?.kind == VehicleKind.MUSCLE) 15f else 11f
            vehicleSpeed += moveY * acceleration * dt
            val drag = if (abs(moveY) < 0.05f) 0.985f else 0.996f
            vehicleSpeed *= drag
            val maxSpeed = car?.kind?.topSpeed ?: 20f
            vehicleSpeed = vehicleSpeed.coerceIn(-maxSpeed * 0.38f, maxSpeed)
            val grip = car?.kind?.grip ?: 1f
            vehicleYaw += moveX * dt * (0.55f + abs(vehicleSpeed) * 0.075f) / grip *
                if (vehicleSpeed < 0f) -1f else 1f
            val nextX = playerX - sin(vehicleYaw) * vehicleSpeed * dt
            val nextZ = playerZ - cos(vehicleYaw) * vehicleSpeed * dt
            if (!blocked(nextX, nextZ, 1.5f)) {
                playerX = nextX
                playerZ = nextZ
            } else {
                vehicleSpeed *= -0.24f
                if (car != null) car.health = (car.health - 7f).coerceAtLeast(0f)
                addWanted(1)
            }
            car?.x = playerX
            car?.z = playerZ
            car?.yaw = vehicleYaw
            car?.speed = vehicleSpeed
            val impact = traffic.firstOrNull { distance(it.x, it.z, playerX, playerZ) < 2.5f }
            if (impact != null && abs(vehicleSpeed) > 4f) {
                impact.speed = -vehicleSpeed * 0.22f
                vehicleSpeed *= 0.72f
                addWanted(1)
            }
        } else {
            val forward = -moveY * 4.4f
            val sideways = moveX * 3.8f
            if (abs(forward) + abs(sideways) > 0.12f) {
                playerYaw = atan2(-sideways, -forward)
                val nx = playerX - sin(playerYaw) * (abs(forward) + abs(sideways) * 0.55f) * dt
                val nz = playerZ - cos(playerYaw) * (abs(forward) + abs(sideways) * 0.55f) * dt
                if (!blocked(nx, nz, 0.42f)) {
                    playerX = nx
                    playerZ = nz
                }
            }
        }

        updateTraffic(dt)
        updatePedestrians(dt)
        updatePolice(dt)
        updateProjectiles(dt)

        if (wantedLevel > 0) {
            quietTime += dt
            if (quietTime > 22f && police.none { distance(it.x, it.z, playerX, playerZ) < 42f }) {
                wantedHeat = (wantedHeat - dt * 1.65f).coerceAtLeast(0f)
                wantedLevel = ceil(wantedHeat / 20f).toInt().coerceIn(0, 5)
            }
        }
        if (health <= 0f) {
            health = 100f
            armor = 35f
            wantedHeat = 0f
            wantedLevel = 0
            playerX = 0f
            playerZ = 0f
            if (driving) setDrivingMode(false)
        }
        lastPlayerX = playerX
        lastPlayerZ = playerZ
    }

    private fun updateTraffic(dt: Float) {
        traffic.forEach { car ->
            if (car.routeAxis == 0) {
                car.z += car.routeSign * (4.2f + car.speed * 0.18f) * dt
                car.yaw = if (car.routeSign > 0f) Math.PI.toFloat() else 0f
                if (abs(car.z) > 88f) car.z = -car.routeSign * 88f
            } else {
                car.x += car.routeSign * 4.6f * dt
                car.yaw = if (car.routeSign > 0f) -Math.PI.toFloat() / 2f else Math.PI.toFloat() / 2f
                if (abs(car.x) > 88f) car.x = -car.routeSign * 88f
            }
            val closeToPlayer = distance(car.x, car.z, playerX, playerZ) < 5f
            if (closeToPlayer && abs(vehicleSpeed) > 2f) car.speed *= 0.985f
            if (abs(car.z % 18f) < 0.25f && car.routeAxis == 0 && (car.x.toInt() % 2 == 0)) {
                if ((car.x.toInt() + car.z.toInt()) % 7 == 0) car.routeAxis = 1
            }
        }
    }

    private fun updatePedestrians(dt: Float) {
        pedestrians.forEach { ped ->
            ped.fleeing = (ped.fleeing - dt).coerceAtLeast(0f)
            val threat = distance(ped.x, ped.z, playerX, playerZ)
            if (threat < 7f && (wantedLevel > 0 || abs(vehicleSpeed) > 8f)) ped.fleeing = 5f
            val direction = if (ped.fleeing > 0f) atan2(ped.x - playerX, ped.z - playerZ) else ped.phase
            ped.yaw = direction
            val pace = if (ped.fleeing > 0f) 3.4f else ped.pace
            ped.x += sin(direction) * pace * dt
            ped.z += cos(direction) * pace * dt
            if (abs(ped.x) > 10f) ped.x = ped.x.coerceIn(-9.2f, 9.2f)
            if (ped.z > 88f) ped.z = -88f
            if (ped.z < -88f) ped.z = 88f
        }
        pedestrians.removeAll { it.health <= 0f }
    }

    private fun updatePolice(dt: Float) {
        if (wantedLevel > 0 && police.size < min(5, wantedLevel + 1) && elapsed % 4.0f < dt) {
            val angle = elapsed * 1.7f
            val sx = playerX + cos(angle) * 48f
            val sz = playerZ + sin(angle) * 48f
            police.add(GameCar(sx, sz, 0f, 7f, VehicleKind.POLICE, true))
        }
        police.forEach { cop ->
            cop.sirenPhase += dt * 8f
            val dx = playerX - cop.x
            val dz = playerZ - cop.z
            val targetYaw = atan2(-dx, -dz)
            var delta = (targetYaw - cop.yaw + Math.PI.toFloat() * 3f) % (Math.PI.toFloat() * 2f) - Math.PI.toFloat()
            cop.yaw += delta.coerceIn(-dt * 1.5f, dt * 1.5f)
            cop.speed = (cop.speed + dt * 2.2f).coerceAtMost(18f + wantedLevel)
            val nx = cop.x - sin(cop.yaw) * cop.speed * dt
            val nz = cop.z - cos(cop.yaw) * cop.speed * dt
            if (!blocked(nx, nz, 1.5f)) {
                cop.x = nx
                cop.z = nz
            } else {
                cop.yaw += 1.2f
            }
            if (distance(cop.x, cop.z, playerX, playerZ) < 4.2f) {
                if (driving) vehicleSpeed *= 0.88f else {
                    if (armor > 0f) armor = (armor - dt * 3f).coerceAtLeast(0f)
                    else health = (health - dt * 2f).coerceAtLeast(0f)
                }
                quietTime = 0f
            }
        }
        police.removeAll { wantedLevel == 0 || distance(it.x, it.z, playerX, playerZ) > 130f }
    }

    private fun updateProjectiles(dt: Float) {
        val iterator = projectiles.iterator()
        while (iterator.hasNext()) {
            val p = iterator.next()
            p.life -= dt
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.z += p.vz * dt
            p.vy -= 9.8f * dt
            var hit = false
            if (!p.fromPolice) {
                val target = pedestrians.firstOrNull { distance(it.x, it.z, p.x, p.z) < 0.9f && p.y < 2.3f }
                if (target != null) {
                    target.health -= if (p.explosive) 100f else 36f
                    target.fleeing = 10f
                    hit = true
                }
            } else if (distance(playerX, playerZ, p.x, p.z) < 1.2f) {
                if (armor > 0f) armor = (armor - 8f).coerceAtLeast(0f) else health = (health - 7f).coerceAtLeast(0f)
                hit = true
            }
            if (p.explosive && (hit || p.life <= 0f)) {
                traffic.forEach { car ->
                    val d = distance(car.x, car.z, p.x, p.z)
                    if (d < 8f) car.speed += (8f - d) * 1.7f
                }
                police.forEach { car ->
                    val d = distance(car.x, car.z, p.x, p.z)
                    if (d < 8f) car.speed += (8f - d) * 1.7f
                }
                hit = true
            }
            if (hit || p.life <= 0f || p.y < 0f) iterator.remove()
        }
        if (wantedLevel > 0 && elapsed % 3.3f < dt) {
            police.minByOrNull { distance(it.x, it.z, playerX, playerZ) }?.let { cop ->
                if (distance(cop.x, cop.z, playerX, playerZ) < 32f) {
                    val dx = playerX - cop.x
                    val dz = playerZ - cop.z
                    val d = sqrt(dx * dx + dz * dz).coerceAtLeast(0.01f)
                    projectiles.add(GameProjectile(cop.x, 1.2f, cop.z, dx / d * 21f, 0f, dz / d * 21f, 1.5f, false, true))
                }
            }
        }
    }

    private fun blocked(x: Float, z: Float, radius: Float): Boolean {
        if (abs(x) > 91f || abs(z) > 91f) return true
        val gx = round(x / 18f) * 18f
        val gz = round(z / 18f) * 18f
        val inBlockX = abs(x - gx) > 4.5f
        val inBlockZ = abs(z - gz) > 4.5f
        return inBlockX && inBlockZ && abs(x - gx) < 8.2f + radius && abs(z - gz) < 8.2f + radius
    }

    private fun distance(ax: Float, az: Float, bx: Float, bz: Float): Float {
        val dx = ax - bx
        val dz = az - bz
        return sqrt(dx * dx + dz * dz)
    }

    fun timeText(): String = String.format("%02d:%02d", gameMinutes / 60, gameMinutes % 60)
    fun currentCarKind(): VehicleKind? = playerCar?.kind
}
