package com.xiuming.xcore.path;

import java.util.ArrayList;
import java.util.List;

public final class MoveProfileCalibrator
{
    private static final double MAX_RESIDUAL = 0.03D;
    private static final int MIN_SAMPLES = 2;

    private MoveProfileCalibrator()
    {
    }

    public static final class Result
    {
        private final MoveProfile profile;
        private final double residual;
        private final boolean success;
        private final String reason;
        private final int samples;

        Result(MoveProfile profile, double residual, boolean success, String reason, int samples)
        {
            this.profile = profile;
            this.residual = residual;
            this.success = success;
            this.reason = reason;
            this.samples = samples;
        }

        public MoveProfile profile() { return this.profile; }

        public double residual() { return this.residual; }

        public boolean success() { return this.success; }

        public String reason() { return this.reason; }

        public int samples() { return this.samples; }
    }

    public static Result calibrate(SimWorld world, MoveProfile base, List<MotionSample> samples)
    {
        if (world == null || base == null || samples == null)
        {
            return new Result(base, Double.POSITIVE_INFINITY, false, "参数不能为 null", 0);
        }
        if (samples.size() < MIN_SAMPLES)
        {
            return new Result(base, Double.POSITIVE_INFINITY, false, "采样不足", samples.size());
        }

        double speed = clamp(base.moveSpeed(), 0.02D, 0.6D);
        double jump = clamp(base.jumpStrength(), 0.1D, 1.2D);
        double gravity = clamp(base.gravity(), 0.02D, 0.3D);
        double best = evaluate(world, base, samples, speed, jump, gravity);

        double speedStep = 0.02D;
        double jumpStep = 0.08D;
        double gravityStep = 0.016D;
        for (int round = 0; round < 10; round++)
        {
            double candidate = clamp(speed + speedStep, 0.02D, 0.6D);
            double error = evaluate(world, base, samples, candidate, jump, gravity);
            if (error < best)
            {
                best = error;
                speed = candidate;
            }
            candidate = clamp(speed - speedStep, 0.02D, 0.6D);
            error = evaluate(world, base, samples, candidate, jump, gravity);
            if (error < best)
            {
                best = error;
                speed = candidate;
            }

            candidate = clamp(jump + jumpStep, 0.1D, 1.2D);
            error = evaluate(world, base, samples, speed, candidate, gravity);
            if (error < best)
            {
                best = error;
                jump = candidate;
            }
            candidate = clamp(jump - jumpStep, 0.1D, 1.2D);
            error = evaluate(world, base, samples, speed, candidate, gravity);
            if (error < best)
            {
                best = error;
                jump = candidate;
            }

            candidate = clamp(gravity + gravityStep, 0.02D, 0.3D);
            error = evaluate(world, base, samples, speed, jump, candidate);
            if (error < best)
            {
                best = error;
                gravity = candidate;
            }
            candidate = clamp(gravity - gravityStep, 0.02D, 0.3D);
            error = evaluate(world, base, samples, speed, jump, candidate);
            if (error < best)
            {
                best = error;
                gravity = candidate;
            }

            speedStep *= 0.5D;
            jumpStep *= 0.5D;
            gravityStep *= 0.5D;
        }

        final MoveProfile profile = base.toBuilder()
                .moveSpeed(speed)
                .jumpStrength(jump)
                .gravity(gravity)
                .measured(true)
                .build();
        if (best > MAX_RESIDUAL)
        {
            return new Result(profile, best, false,
                    "模拟与实测残差过大，可能是模组改变了移动规则或采样不在平地", samples.size());
        }
        return new Result(profile, best, true, "", samples.size());
    }

    private static double evaluate(SimWorld world, MoveProfile base, List<MotionSample> samples,
            double speed, double jump, double gravity)
    {
        final MoveProfile profile = base.toBuilder()
                .moveSpeed(speed)
                .jumpStrength(jump)
                .gravity(gravity)
                .build();
        double total = 0.0D;
        for (int i = 0; i < samples.size(); i++)
        {
            final MotionSample sample = samples.get(i);
            final MoveState predicted = MoveEngine.step(world, profile, sample.before(), sample.input());
            total += error(predicted, sample.after());
        }
        return total / (double) samples.size();
    }

    private static double error(MoveState a, MoveState b)
    {
        final double dx = a.x() - b.x();
        final double dy = a.y() - b.y();
        final double dz = a.z() - b.z();
        final double dvx = a.vx() - b.vx();
        final double dvy = a.vy() - b.vy();
        final double dvz = a.vz() - b.vz();
        return Math.sqrt(dx * dx + dy * dy + dz * dz) + Math.sqrt(dvx * dvx + dvy * dvy + dvz * dvz);
    }

    private static double clamp(double value, double min, double max)
    {
        if (Double.isNaN(value) || Double.isInfinite(value))
        {
            return min;
        }
        return Math.max(min, Math.min(max, value));
    }

    public static List<MotionSample> samples(List<MoveInput> inputs, List<MoveState> states)
    {
        final List<MotionSample> out = new ArrayList<MotionSample>();
        if (inputs == null || states == null || states.size() != inputs.size() + 1)
        {
            return out;
        }
        for (int i = 0; i < inputs.size(); i++)
        {
            out.add(new MotionSample(inputs.get(i), states.get(i), states.get(i + 1)));
        }
        return out;
    }
}
