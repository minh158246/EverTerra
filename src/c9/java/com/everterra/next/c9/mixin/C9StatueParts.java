package com.everterra.next.c9.mixin;
import com.everterra.next.mining.OlympianStatues;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(OlympianStatues.StatueBlock.class)
public interface C9StatueParts {
    @Accessor("parts") int[] c9$parts();
}
