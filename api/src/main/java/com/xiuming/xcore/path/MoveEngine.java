package com.xiuming.xcore.path;

import java.util.ArrayList;
import java.util.List;

public final class MoveEngine
{
    private MoveEngine()
    {
    }

    public static MoveState step(SimWorld world, MoveProfile profile, MoveState state, MoveInput input)
    {
        if (world == null || profile == null || state == null || input == null)
        {
            throw new IllegalArgumentException("world/profile/state/input 不能为 null");
        }

        final Sim sim = new Sim(world, profile, state, input);
        return sim.run();
    }

    private static final class Sim
    {
        private static final double EPS = 1.0E-7D;

        private final SimWorld w;
        private final MoveProfile p;
        private final MoveInput in;
        private final List<SimBox> boxes = new ArrayList<SimBox>();

        private double x;
        private double y;
        private double z;
        private double vx;
        private double vy;
        private double vz;
        private float yaw;
        private float pitch;
        private boolean onGround;
        private boolean hCol;
        private boolean hColMinor;
        private boolean sprinting;
        private boolean crouching;
        private boolean swimming;
        private boolean inWater;
        private boolean inLava;
        private boolean underwater;
        private boolean onClimbable;
        private boolean shiftDown;
        private boolean flying;
        private int noJumpDelay;
        private float fallDistance;
        private float landingFall;
        private double airPeakY;
        private double stuckX;
        private double stuckY;
        private double stuckZ;
        private double waterHeight;
        private double lavaHeight;
        private float xxaNow;
        private float zzaNow;

        Sim(SimWorld world, MoveProfile profile, MoveState state, MoveInput input)
        {
            this.w = world;
            this.p = profile;
            this.in = input;
            this.x = state.x();
            this.y = state.y();
            this.z = state.z();
            this.vx = state.vx();
            this.vy = state.vy();
            this.vz = state.vz();
            this.yaw = input.yaw();
            this.pitch = input.pitch();
            this.onGround = state.onGround();
            this.hCol = state.horizontalCollision();
            this.hColMinor = state.horizontalCollisionMinor();
            this.sprinting = state.sprinting();
            this.crouching = state.crouching();
            this.swimming = state.swimming();
            this.flying = state.flying();
            this.shiftDown = state.shiftDown();
            this.noJumpDelay = state.noJumpDelay();
            this.fallDistance = state.fallDistance();
            this.airPeakY = state.onGround() || state.inWater() ? state.y() : state.y() + state.fallDistance();
            this.stuckX = state.stuckX();
            this.stuckY = state.stuckY();
            this.stuckZ = state.stuckZ();
        }

        MoveState run()
        {
            this.landingFall = 0.0F;
            final boolean prevSprint = this.sprinting;
            final boolean poseCrouch = this.crouching;
            final boolean poseSwim = this.swimming;

            this.scanFluids(poseCrouch, poseSwim);
            if (this.inWater)
            {
                this.fallDistance = 0.0F;
            }

            this.swimming = prevSprint && this.inWater && !this.flying;
            if (this.swimming)
            {
                this.crouching = false;
            }

            final boolean fitsCrouch = this.fits(this.p.width(true, false), this.p.height(true, false));
            final boolean fitsStand = this.fits(this.p.width(false, false), this.p.height(false, false));
            this.crouching = !this.flying && !this.swimming && fitsCrouch && (this.shiftDown || !fitsStand);

            float xxa = this.in.strafe();
            float zza = this.in.forward();
            if (this.crouching || this.swimming)
            {
                final float sc = (float) this.p.sneakingInputScale();
                xxa *= sc;
                zza *= sc;
            }

            this.underwater = this.inWater && this.eyeInWater(this.y + eyeHeight(this.crouching, this.swimming));

            this.updateSprinting(zza);

            if (this.noJumpDelay > 0)
            {
                this.noJumpDelay--;
            }

            if (this.p.horizontalZeroTogether())
            {
                if (this.vx * this.vx + this.vz * this.vz < 9.0E-6D)
                {
                    this.vx = 0.0D;
                    this.vz = 0.0D;
                }
            }
            else
            {
                if (Math.abs(this.vx) < 0.003D)
                {
                    this.vx = 0.0D;
                }
                if (Math.abs(this.vz) < 0.003D)
                {
                    this.vz = 0.0D;
                }
            }

            if (Math.abs(this.vy) < 0.003D)
            {
                this.vy = 0.0D;
            }

            this.doJump();

            xxa *= 0.98F;
            zza *= 0.98F;
            this.xxaNow = xxa;
            this.zzaNow = zza;

            this.travel(xxa, zza);

            return this.toState();
        }

        private void updateSprinting(float zza)
        {
            final boolean hasForward = zza > 1.0E-5F;
            final boolean enough = this.underwater ? hasForward : zza >= 0.8F;
            if (!this.sprinting && enough && this.p.canSprint() && this.in.sprint())
            {
                this.sprinting = true;
            }

            if (this.sprinting)
            {
                boolean stop = !hasForward || !this.p.canSprint()
                        || (this.hCol && !this.hColMinor)
                        || (this.inWater && !this.underwater);
                if (this.swimming)
                {
                    stop = stop || (!this.onGround && !this.in.sneak() && !hasForward);
                }
                if (stop)
                {
                    this.sprinting = false;
                }
            }
        }

        private void doJump()
        {
            if (!this.in.jump())
            {
                this.noJumpDelay = 0;
                return;
            }

            final double fluidH = this.inLava ? this.lavaHeight : this.waterHeight;
            final boolean waterFlag = this.inWater && fluidH > 0.0D;
            final double threshold = 0.4D;
            if (!waterFlag || (this.onGround && !(fluidH > threshold)))
            {
                if (!this.inLava || (this.onGround && !(fluidH > threshold)))
                {
                    if ((this.onGround || (waterFlag && fluidH <= threshold)) && this.noJumpDelay == 0)
                    {
                        this.jumpFromGround();
                        this.noJumpDelay = 10;
                    }
                }
                else
                {
                    this.vy += 0.04F;
                }
            }
            else
            {
                this.vy += 0.04F;
            }
        }

        private void jumpFromGround()
        {
            final float power = (float) (this.p.jumpStrength() * this.blockJumpFactorAt() + this.p.jumpBoost());
            if (power <= 1.0E-5F)
            {
                return;
            }

            if (this.p.jumpKeepsVelocity())
            {
                this.vy = Math.max((double) power, this.vy);
            }
            else
            {
                this.vy = (double) power;
            }

            if (this.sprinting)
            {
                final float rad = this.yaw * 0.017453292F;
                final float sin = (float) Math.sin((double) rad);
                final float cos = (float) Math.cos((double) rad);
                this.vx += (double) (-sin) * 0.2D;
                this.vz += (double) cos * 0.2D;
            }
        }

        private double blockJumpFactorAt()
        {
            final int bx = floor(this.x);
            final int by = floor(this.y);
            final int bz = floor(this.z);
            final double feet = this.w.blockJumpFactor(bx, by, bz);
            if (feet != 1.0D)
            {
                return feet;
            }
            return this.w.blockJumpFactor(bx, floor(this.y - 0.500001D), bz);
        }

        private void travel(float xxa, float zza)
        {
            double gravity = this.p.gravity();
            final boolean fallingAtStart = this.vy <= 0.0D;
            if (fallingAtStart && this.p.slowFalling())
            {
                gravity = Math.min(gravity, 0.01D);
            }

            final double speed = this.p.moveSpeed() * (this.sprinting ? 1.3D : 1.0D);
            final double startY = this.y;
            final boolean affected = !this.p.flying();

            if (this.inWater && affected)
            {
                float f4 = this.sprinting ? 0.9F : 0.8F;
                float f5 = 0.02F;
                if (this.p.waterEfficiencyFraction())
                {
                    float f6 = (float) this.p.waterEfficiency();
                    if (!this.onGround)
                    {
                        f6 *= 0.5F;
                    }
                    if (f6 > 0.0F)
                    {
                        f4 += (0.54600006F - f4) * f6;
                        f5 += ((float) speed - f5) * f6;
                    }
                }
                else
                {
                    float h = (float) this.p.depthStriderLevel();
                    if (h > 3.0F)
                    {
                        h = 3.0F;
                    }
                    if (!this.onGround)
                    {
                        h *= 0.5F;
                    }
                    if (h > 0.0F)
                    {
                        f4 += (0.54600006F - f4) * h / 3.0F;
                        f5 += ((float) speed - f5) * h / 3.0F;
                    }
                }

                if (this.p.dolphinsGrace())
                {
                    f4 = 0.96F;
                }

                this.addInput(f5, xxa, zza, this.yaw);
                this.applyClimbable();
                this.move();
                if (this.hCol && this.onClimbable)
                {
                    this.vy = 0.2F;
                }

                this.vx *= (double) f4;
                this.vy *= 0.8F;
                this.vz *= (double) f4;
                this.vy = this.fluidFallingAdjusted(gravity, fallingAtStart);
                this.jumpOutOfFluid(startY);
            }
            else if (this.inLava && affected)
            {
                this.addInput(0.02F, xxa, zza, this.yaw);
                this.applyClimbable();
                this.move();
                if (this.lavaHeight <= 0.4D)
                {
                    this.vx *= 0.5D;
                    this.vy *= 0.8F;
                    this.vz *= 0.5D;
                    this.vy = this.fluidFallingAdjusted(gravity, fallingAtStart);
                }
                else
                {
                    this.vx *= 0.5D;
                    this.vy *= 0.5D;
                    this.vz *= 0.5D;
                }

                if (gravity != 0.0D)
                {
                    this.vy -= gravity / 4.0D;
                }

                this.jumpOutOfFluid(startY);
            }
            else
            {
                final int bx = floor(this.x);
                final int by = floor(this.y - 0.500001D);
                final int bz = floor(this.z);
                final float friction = (float) this.w.blockFriction(bx, by, bz);
                final float f3 = this.onGround ? friction * 0.91F : 0.91F;
                final float accel;
                if (this.onGround)
                {
                    accel = (float) (speed * (0.21600002F / (friction * friction * friction)));
                }
                else
                {
                    accel = this.sprinting ? (float) this.p.sprintAirAcceleration() : (float) this.p.airAcceleration();
                }

                this.addInput(accel, xxa, zza, this.yaw);
                this.applyClimbable();
                this.move();
                final boolean powderWalk = this.p.leatherBoots()
                        && this.w.isPowderSnow(floor(this.x), floor(this.y), floor(this.z));
                if ((this.hCol || this.in.jump()) && (this.onClimbable || powderWalk))
                {
                    this.vy = 0.2D;
                }

                double d2 = this.vy;
                if (this.p.levitationAmplifier() >= 0)
                {
                    d2 += (0.05D * (double) (this.p.levitationAmplifier() + 1) - this.vy) * 0.2D;
                }
                else
                {
                    d2 -= gravity;
                }

                this.vx *= (double) f3;
                this.vy = d2 * 0.98F;
                this.vz *= (double) f3;
            }
        }

        private double fluidFallingAdjusted(double gravity, boolean fallingAtStart)
        {
            if (gravity == 0.0D || this.sprinting)
            {
                return this.vy;
            }

            final double e;
            if (fallingAtStart && Math.abs(this.vy - 0.005D) >= 0.003D
                    && Math.abs(this.vy - gravity / 16.0D) < 0.003D)
            {
                e = -0.003D;
            }
            else
            {
                e = this.vy - gravity / 16.0D;
            }
            return e;
        }

        private void jumpOutOfFluid(double startY)
        {
            if (this.hCol && this.noCollision(this.x, this.y, this.z, this.height(),
                    this.vx, this.vy + 0.6F - this.y + startY, this.vz))
            {
                this.vy = 0.3F;
            }
        }

        private void addInput(float accel, float xxa, float zza, float yawDeg)
        {
            double fx = (double) xxa;
            double fz = (double) zza;
            final double lenSqr = fx * fx + fz * fz;
            if (lenSqr < 1.0E-7D)
            {
                return;
            }

            if (lenSqr > 1.0D)
            {
                final double inv = 1.0D / Math.sqrt(lenSqr);
                fx *= inv;
                fz *= inv;
            }

            fx *= (double) accel;
            fz *= (double) accel;
            final float rad = yawDeg * 0.017453292F;
            final float cos = (float) Math.cos((double) rad);
            final float sin = (float) Math.sin((double) rad);
            this.vx += fx * (double) cos - fz * (double) sin;
            this.vy += 0.0D;
            this.vz += fz * (double) cos + fx * (double) sin;
        }

        private void applyClimbable()
        {
            this.onClimbable = this.w.isClimbable(floor(this.x), floor(this.y), floor(this.z));
            if (!this.onClimbable)
            {
                return;
            }

            this.fallDistance = 0.0F;
            this.vx = clamp(this.vx, -0.15D, 0.15D);
            this.vz = clamp(this.vz, -0.15D, 0.15D);
            double g = Math.max(this.vy, -0.15D);
            if (g < 0.0D && !this.w.isScaffolding(floor(this.x), floor(this.y), floor(this.z))
                    && this.in.sneak())
            {
                g = 0.0D;
            }
            this.vy = g;
        }

        private void move()
        {
            double dx = this.vx;
            double dy = this.vy;
            double dz = this.vz;
            if (this.stuckX * this.stuckX + this.stuckY * this.stuckY + this.stuckZ * this.stuckZ > 1.0E-7D)
            {
                dx *= this.stuckX;
                dy *= this.stuckY;
                dz *= this.stuckZ;
                this.stuckX = 0.0D;
                this.stuckY = 0.0D;
                this.stuckZ = 0.0D;
                this.vx = 0.0D;
                this.vy = 0.0D;
                this.vz = 0.0D;
            }

            if (this.crouching && !this.flying && dy <= 0.0D)
            {
                final double[] off = this.backOffFromEdge(dx, dy, dz);
                dx = off[0];
                dy = off[1];
                dz = off[2];
            }

            final double[] clipped = this.collideMove(dx, dy, dz);
            if (clipped[0] * clipped[0] + clipped[1] * clipped[1] + clipped[2] * clipped[2] > 1.0E-7D)
            {
                this.x += clipped[0];
                this.y += clipped[1];
                this.z += clipped[2];
            }

            final boolean xDiff = !mthEqual(dx, clipped[0]);
            final boolean zDiff = !mthEqual(dz, clipped[2]);
            this.hCol = xDiff || zDiff;
            final boolean vCol = dy != clipped[1];
            final boolean vColBelow = vCol && dy < 0.0D;
            this.hColMinor = this.hCol && this.isHorizontalCollisionMinor(clipped[0], clipped[2]);
            this.onGround = vColBelow;

            if (this.inWater || this.onClimbable)
            {
                this.airPeakY = this.y;
            }
            if (this.onGround)
            {

                this.landingFall = (float) Math.max((double) this.fallDistance, this.airPeakY - this.y);
                this.airPeakY = this.y;
                this.fallDistance = 0.0F;
            }
            else
            {
                if (dy < 0.0D)
                {
                    this.fallDistance -= (float) dy;
                }
                if (this.y > this.airPeakY)
                {
                    this.airPeakY = this.y;
                }
            }

            if (this.hCol)
            {
                if (xDiff)
                {
                    this.vx = 0.0D;
                }
                if (zDiff)
                {
                    this.vz = 0.0D;
                }
            }

            final int lx = floor(this.x);
            final int ly = floor(this.y - 0.2D);
            final int lz = floor(this.z);
            if (vCol)
            {

                if (this.w.isSlime(lx, ly, lz) && !this.in.sneak())
                {
                    if (this.vy < 0.0D)
                    {
                        this.vy = -this.vy;
                    }
                }
                else
                {
                    this.vy = 0.0D;
                }
            }

            if (this.onGround && this.w.isSlime(lx, ly, lz) && !this.in.sneak()
                    && Math.abs(this.vy) < 0.1D)
            {
                final double d1 = 0.4D + Math.abs(this.vy) * 0.2D;
                this.vx *= d1;
                this.vz *= d1;
            }

            this.checkInsideBlocks();

            final double sf = this.blockSpeedFactor();
            this.vx *= sf;
            this.vz *= sf;
        }

        private double blockSpeedFactor()
        {
            if (this.inWater || this.inLava)
            {
                return 1.0D;
            }

            double f = this.w.blockSpeedFactor(floor(this.x), floor(this.y), floor(this.z));
            if (f != 1.0D)
            {
                return f;
            }

            f = this.w.blockSpeedFactor(floor(this.x), floor(this.y - 0.500001D), floor(this.z));
            return f;
        }

        private double[] collideMove(double dx, double dy, double dz)
        {
            final double[] bb = this.bbox();
            final boolean wasOnGround = this.onGround;
            this.collect(bb[0] + Math.min(dx, 0.0D), bb[1] + Math.min(dy, 0.0D), bb[2] + Math.min(dz, 0.0D),
                    bb[3] + Math.max(dx, 0.0D), bb[4] + Math.max(dy, 0.0D), bb[5] + Math.max(dz, 0.0D));
            final double[] vec = (dx == 0.0D && dy == 0.0D && dz == 0.0D)
                    ? new double[] {0.0D, 0.0D, 0.0D}
                    : collideWithShapes(dx, dy, dz, bb, this.boxes);

            final boolean xDiff = dx != vec[0];
            final boolean yDiff = dy != vec[1];
            final boolean zDiff = dz != vec[2];
            final boolean falling = yDiff && dy < 0.0D;
            final double step = this.p.stepHeight();

            if (step > 0.0D && (falling || wasOnGround) && (xDiff || zDiff))
            {
                if (this.p.candidateStepHeights())
                {
                    final double[] bb1 = falling
                            ? new double[] {bb[0], bb[1] + vec[1], bb[2], bb[3], bb[4] + vec[1], bb[5]}
                            : bb;
                    double[] region = expandTowards(bb1, dx, step, dz);
                    if (!falling)
                    {
                        region = expandTowards(region, 0.0D, -1.0E-5F, 0.0D);
                    }
                    this.collect(region[0], region[1], region[2], region[3], region[4], region[5]);
                    final double[] bb1Copy = bb1.clone();
                    final List<SimBox> stepBoxes = new ArrayList<SimBox>(this.boxes);
                    final float[] heights = collectStepHeights(bb1Copy, stepBoxes, (float) step, (float) vec[1]);
                    for (int i = 0; i < heights.length; i++)
                    {
                        final double[] v33 = collideWithShapes(dx, (double) heights[i], dz, bb1Copy, stepBoxes);
                        if (hSqr(v33) > hSqr(vec))
                        {
                            final double d0 = bb[1] - bb1Copy[1];
                            return new double[] {v33[0], v33[1] - d0, v33[2]};
                        }
                    }
                }
                else
                {
                    double[] v33 = collideWithShapes(dx, step, dz, bb, this.boxes);
                    final double[] bbExp = expandTowards(bb, dx, 0.0D, dz);
                    final double[] v34 = collideWithShapes(0.0D, step, 0.0D, bbExp, this.boxes);
                    if (v34[1] < step)
                    {
                        final double[] bbMoved = offset(bbExp, v34[0], v34[1], v34[2]);
                        final double[] v35 = collideWithShapes(dx, 0.0D, dz, bbMoved, this.boxes);
                        final double[] sum = new double[] {v35[0] + v34[0], v35[1] + v34[1], v35[2] + v34[2]};
                        if (hSqr(sum) > hSqr(v33))
                        {
                            v33 = sum;
                        }
                    }

                    if (hSqr(v33) > hSqr(vec))
                    {
                        final double[] bbMoved2 = offset(bb, v33[0], v33[1], v33[2]);
                        final double[] extra = collideWithShapes(0.0D, -v33[1] + dy, 0.0D, bbMoved2, this.boxes);
                        return new double[] {v33[0] + extra[0], v33[1] + extra[1], v33[2] + extra[2]};
                    }
                }
            }

            return vec;
        }

        private double[] backOffFromEdge(double dx, double dy, double dz)
        {
            final float step = (float) this.p.stepHeight();
            if (!this.isAboveGround(step) || !this.in.sneak())
            {
                return new double[] {dx, dy, dz};
            }

            double d0 = dx;
            double d1 = dz;
            final double d3 = Math.signum(d0) * 0.05D;
            final double d4 = Math.signum(d1) * 0.05D;
            while (d0 != 0.0D && this.canFallAtLeast(d0, 0.0D, step))
            {
                if (Math.abs(d0) <= 0.05D)
                {
                    d0 = 0.0D;
                    break;
                }
                d0 -= d3;
            }

            while (d1 != 0.0D && this.canFallAtLeast(0.0D, d1, step))
            {
                if (Math.abs(d1) <= 0.05D)
                {
                    d1 = 0.0D;
                    break;
                }
                d1 -= d4;
            }

            while (d0 != 0.0D && d1 != 0.0D && this.canFallAtLeast(d0, d1, step))
            {
                if (Math.abs(d0) <= 0.05D)
                {
                    d0 = 0.0D;
                }
                else
                {
                    d0 -= d3;
                }
                if (Math.abs(d1) <= 0.05D)
                {
                    d1 = 0.0D;
                }
                else
                {
                    d1 -= d4;
                }
            }

            return new double[] {d0, dy, d1};
        }

        private boolean isAboveGround(float step)
        {
            return this.onGround
                    || (this.fallDistance < step && !this.canFallAtLeast(0.0D, 0.0D, step - this.fallDistance));
        }

        private boolean canFallAtLeast(double dx, double dz, float step)
        {
            final double[] bb = this.bbox();
            return this.noCollisionBox(new double[] {bb[0] + dx, bb[1] - (double) step - 1.0E-5D, bb[2] + dz,
                    bb[3] + dx, bb[1], bb[5] + dz});
        }

        private boolean isHorizontalCollisionMinor(double cx, double cz)
        {
            final float f = this.yaw * 0.017453292F;
            final double d0 = (double) ((float) Math.sin((double) f));
            final double d1 = (double) ((float) Math.cos((double) f));
            final double d2 = (double) this.xxaNow * d1 - (double) this.zzaNow * d0;
            final double d3 = (double) this.zzaNow * d1 + (double) this.xxaNow * d0;
            final double d4 = d2 * d2 + d3 * d3;
            final double d5 = cx * cx + cz * cz;
            if (!(d4 < 1.0E-5F) && !(d5 < 1.0E-5F))
            {
                final double d6 = d2 * cx + d3 * cz;
                double ratio = d6 / Math.sqrt(d4 * d5);
                if (ratio > 1.0D)
                {
                    ratio = 1.0D;
                }
                else if (ratio < -1.0D)
                {
                    ratio = -1.0D;
                }
                final double d7 = Math.acos(ratio);
                return d7 < 0.13962634F;
            }
            return false;
        }

        private void checkInsideBlocks()
        {
            final double width = this.width();
            final double minX = this.x - width / 2.0D + 1.0E-7D;
            final double maxX = this.x + width / 2.0D - 1.0E-7D;
            final double minY = this.y + 1.0E-7D;
            final double maxY = this.y + this.height() - 1.0E-7D;
            final double minZ = this.z - width / 2.0D + 1.0E-7D;
            final double maxZ = this.z + width / 2.0D - 1.0E-7D;
            final int x0 = floor(minX);
            final int x1 = floor(maxX);
            final int y0 = floor(minY);
            final int y1 = floor(maxY);
            final int z0 = floor(minZ);
            final int z1 = floor(maxZ);

            for (int bx = x0; bx <= x1; bx++)
            {
                for (int by = y0; by <= y1; by++)
                {
                    for (int bz = z0; bz <= z1; bz++)
                    {
                        if (this.w.isWeb(bx, by, bz))
                        {
                            this.stuckX = 0.25D;
                            this.stuckY = 0.05D;
                            this.stuckZ = 0.25D;
                            this.fallDistance = 0.0F;
                        }
                        else if (this.w.isSweetBerryBush(bx, by, bz))
                        {
                            this.stuckX = 0.8D;
                            this.stuckY = 0.75D;
                            this.stuckZ = 0.8D;
                            this.fallDistance = 0.0F;
                        }
                        else if (this.w.isPowderSnow(bx, by, bz) && !this.p.leatherBoots())
                        {
                            this.stuckX = 0.9D;
                            this.stuckY = 1.5D;
                            this.stuckZ = 0.9D;
                            this.fallDistance = 0.0F;
                        }

                        if (this.w.isHoney(bx, by, bz) && !this.onGround
                                && this.y <= (double) by + 0.9375D - 1.0E-7D && this.vy < -0.08D)
                        {
                            final double d0 = Math.abs(this.x - ((double) bx + 0.5D));
                            final double d1 = Math.abs(this.z - ((double) bz + 0.5D));
                            final double d2 = 0.4375D + this.width() / 2.0D - 1.0E-7D;
                            if (d0 > d2 || d1 > d2)
                            {
                                if (this.vy < -0.13D)
                                {
                                    final double k = -0.05D / this.vy;
                                    this.vx *= k;
                                    this.vz *= k;
                                    this.vy = -0.05D;
                                }
                                else
                                {
                                    this.vy = -0.05D;
                                }
                                this.fallDistance = 0.0F;
                            }
                        }
                    }
                }
            }
        }

        private double[] collideWithShapes(double dx, double dy, double dz, double[] bb, List<SimBox> colliders)
        {
            if (colliders.isEmpty())
            {
                return new double[] {dx, dy, dz};
            }

            double ex = dx;
            double ey = dy;
            double ez = dz;
            final double[] box = bb.clone();
            if (ey != 0.0D)
            {
                ey = clipAxis(1, box, colliders, ey);
                if (ey != 0.0D)
                {
                    box[1] += ey;
                    box[4] += ey;
                }
            }

            final boolean zFirst = Math.abs(ex) < Math.abs(ez);
            if (zFirst && ez != 0.0D)
            {
                ez = clipAxis(2, box, colliders, ez);
                if (ez != 0.0D)
                {
                    box[2] += ez;
                    box[5] += ez;
                }
            }

            if (ex != 0.0D)
            {
                ex = clipAxis(0, box, colliders, ex);
                if (!zFirst && ex != 0.0D)
                {
                    box[0] += ex;
                    box[3] += ex;
                }
            }

            if (!zFirst && ez != 0.0D)
            {
                ez = clipAxis(2, box, colliders, ez);
            }

            return new double[] {ex, ey, ez};
        }

        private static double clipAxis(int axis, double[] b, List<SimBox> colliders, double delta)
        {
            if (Math.abs(delta) < EPS)
            {
                return 0.0D;
            }

            double result = delta;
            for (int i = 0; i < colliders.size(); i++)
            {
                final SimBox box = colliders.get(i);
                final boolean overlaps;
                final double min;
                final double max;
                if (axis == 0)
                {
                    overlaps = b[1] < box.maxY() && b[4] > box.minY() && b[2] < box.maxZ() && b[5] > box.minZ();
                    min = box.minX();
                    max = box.maxX();
                }
                else if (axis == 1)
                {
                    overlaps = b[0] < box.maxX() && b[3] > box.minX() && b[2] < box.maxZ() && b[5] > box.minZ();
                    min = box.minY();
                    max = box.maxY();
                }
                else
                {
                    overlaps = b[0] < box.maxX() && b[3] > box.minX() && b[1] < box.maxY() && b[4] > box.minY();
                    min = box.minZ();
                    max = box.maxZ();
                }

                if (!overlaps)
                {
                    continue;
                }

                final double base = axis == 0 ? b[3] : (axis == 1 ? b[4] : b[5]);
                final double low = axis == 0 ? b[0] : (axis == 1 ? b[1] : b[2]);
                if (delta > 0.0D)
                {
                    final double d = min - base;
                    if (d >= -EPS && d < result)
                    {
                        result = d;
                    }
                }
                else
                {
                    final double d = max - low;
                    if (d <= EPS && d > result)
                    {
                        result = d;
                    }
                }
            }

            return Math.abs(result) < EPS ? 0.0D : result;
        }

        private static float[] collectStepHeights(double[] bb, List<SimBox> colliders, float maxStep, float skipY)
        {
            final java.util.TreeSet<Float> set = new java.util.TreeSet<Float>();
            for (int i = 0; i < colliders.size(); i++)
            {
                final SimBox box = colliders.get(i);
                addStepHeight(set, (float) (box.minY() - bb[1]), maxStep, skipY);
                addStepHeight(set, (float) (box.maxY() - bb[1]), maxStep, skipY);
            }

            final float[] out = new float[set.size()];
            int i = 0;
            for (java.util.Iterator<Float> it = set.iterator(); it.hasNext(); )
            {
                out[i++] = it.next().floatValue();
            }
            return out;
        }

        private static void addStepHeight(java.util.TreeSet<Float> set, float h, float maxStep, float skipY)
        {
            if (h >= 0.0F && h != skipY && h <= maxStep)
            {
                set.add(Float.valueOf(h));
            }
        }

        private double width()
        {
            return this.p.width(this.crouching, this.swimming);
        }

        private double height()
        {
            return this.p.height(this.crouching, this.swimming);
        }

        private double[] bbox()
        {
            final double half = this.width() / 2.0D;
            return new double[] {this.x - half, this.y, this.z - half,
                    this.x + half, this.y + this.height(), this.z + half};
        }

        private void collect(double minX, double minY, double minZ, double maxX, double maxY, double maxZ)
        {
            this.boxes.clear();
            this.w.addCollisionBoxes(minX, minY, minZ, maxX, maxY, maxZ, this.boxes);
        }

        private boolean fits(double width, double height)
        {
            this.collect(this.x - width / 2.0D, this.y, this.z - width / 2.0D,
                    this.x + width / 2.0D, this.y + height, this.z + width / 2.0D);
            final double minX = this.x - width / 2.0D;
            final double minY = this.y;
            final double minZ = this.z - width / 2.0D;
            final double maxX = this.x + width / 2.0D;
            final double maxY = this.y + height;
            final double maxZ = this.z + width / 2.0D;
            for (int i = 0; i < this.boxes.size(); i++)
            {
                final SimBox b = this.boxes.get(i);
                if (minX < b.maxX() && maxX > b.minX() && minY < b.maxY() && maxY > b.minY()
                        && minZ < b.maxZ() && maxZ > b.minZ())
                {
                    return false;
                }
            }
            return true;
        }

        private boolean noCollisionBox(double[] b)
        {
            this.collect(b[0], b[1], b[2], b[3], b[4], b[5]);
            for (int i = 0; i < this.boxes.size(); i++)
            {
                final SimBox s = this.boxes.get(i);
                if (b[0] < s.maxX() && b[3] > s.minX() && b[1] < s.maxY() && b[4] > s.minY()
                        && b[2] < s.maxZ() && b[5] > s.minZ())
                {
                    return false;
                }
            }
            return true;
        }

        private boolean noCollision(double px, double py, double pz, double height, double dx, double dy, double dz)
        {
            final double half = this.width() / 2.0D;
            return this.noCollisionBox(new double[] {px - half + dx, py + dy, pz - half + dz,
                    px + half + dx, py + height + dy, pz + half + dz});
        }

        private void scanFluids(boolean crouch, boolean swim)
        {
            final double h = this.p.height(crouch, swim);
            final double half = this.p.width(crouch, swim) / 2.0D;
            this.waterHeight = this.fluidHeightIn(this.x - half, this.y, this.z - half,
                    this.x + half, this.y + h, this.z + half, true);
            this.lavaHeight = this.fluidHeightIn(this.x - half, this.y, this.z - half,
                    this.x + half, this.y + h, this.z + half, false);
            this.inWater = this.waterHeight > 0.0D;
            this.inLava = this.lavaHeight > 0.0D;
        }

        private double fluidHeightIn(double minX, double minY, double minZ, double maxX, double maxY, double maxZ,
                boolean water)
        {
            final double sx0 = minX + 0.001D;
            final double sy0 = minY + 0.001D;
            final double sz0 = minZ + 0.001D;
            final double sx1 = maxX - 0.001D;
            final double sy1 = maxY - 0.001D;
            final double sz1 = maxZ - 0.001D;
            final int x0 = floor(sx0);
            final int x1 = ceil(sx1);
            final int y0 = floor(sy0);
            final int y1 = ceil(sy1);
            final int z0 = floor(sz0);
            final int z1 = ceil(sz1);
            double d = 0.0D;
            for (int bx = x0; bx < x1; bx++)
            {
                for (int by = y0; by < y1; by++)
                {
                    for (int bz = z0; bz < z1; bz++)
                    {
                        final boolean hit = water ? this.w.isWater(bx, by, bz) : this.w.isLava(bx, by, bz);
                        if (!hit)
                        {
                            continue;
                        }

                        final double fh = (double) by + this.w.fluidHeight(bx, by, bz);
                        if (fh >= sy0)
                        {
                            final double e = fh - sy0;
                            if (e > d)
                            {
                                d = e;
                            }
                        }
                    }
                }
            }
            return d;
        }

        private boolean eyeInWater(double eyeY)
        {
            final int bx = floor(this.x);
            final int by = floor(eyeY);
            final int bz = floor(this.z);
            return this.w.isWater(bx, by, bz) && eyeY < (double) by + this.w.fluidHeight(bx, by, bz);
        }

        private MoveState toState()
        {
            final MoveState.Builder b = MoveState.builder();
            b.pos(this.x, this.y, this.z)
                    .velocity(this.vx, this.vy, this.vz)
                    .yaw(this.yaw)
                    .pitch(this.pitch)
                    .onGround(this.onGround)
                    .horizontalCollision(this.hCol)
                    .horizontalCollisionMinor(this.hColMinor)
                    .sprinting(this.sprinting)
                    .crouching(this.crouching)
                    .swimming(this.swimming)
                    .inWater(this.inWater)
                    .inLava(this.inLava)
                    .underwater(this.underwater)
                    .onClimbable(this.onClimbable)
                    .shiftDown(this.in.sneak())
                    .flying(this.flying)
                    .noJumpDelay(this.noJumpDelay)
                    .fallDistance(this.fallDistance)
                    .landingFallDistance(this.landingFall)
                    .stuckSpeedMultiplier(this.stuckX, this.stuckY, this.stuckZ);
            return b.build();
        }

        private static double clip(double value, double min, double max)
        {
            return value < min ? min : (value > max ? max : value);
        }
    }

    private static double clamp(double value, double min, double max)
    {
        return value < min ? min : (value > max ? max : value);
    }

    private static int floor(double value)
    {
        return (int) Math.floor(value);
    }

    private static int ceil(double value)
    {
        return (int) Math.ceil(value);
    }

    private static boolean mthEqual(double a, double b)
    {

        return Math.abs(b - a) < 1.0E-5F;
    }

    private static float eyeHeight(boolean crouch, boolean swim)
    {
        return swim ? 0.4F : (crouch ? 1.27F : 1.62F);
    }

    private static double[] expandTowards(double[] b, double dx, double dy, double dz)
    {
        return new double[] {
                b[0] + Math.min(dx, 0.0D), b[1] + Math.min(dy, 0.0D), b[2] + Math.min(dz, 0.0D),
                b[3] + Math.max(dx, 0.0D), b[4] + Math.max(dy, 0.0D), b[5] + Math.max(dz, 0.0D)
        };
    }

    private static double[] offset(double[] b, double dx, double dy, double dz)
    {
        return new double[] {b[0] + dx, b[1] + dy, b[2] + dz, b[3] + dx, b[4] + dy, b[5] + dz};
    }

    private static double hSqr(double[] v)
    {
        return v[0] * v[0] + v[2] * v[2];
    }
}
