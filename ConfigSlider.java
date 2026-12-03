package dev.pvp.visuals;

import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;

import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;

public class ConfigSlider extends SliderWidget {
    private final String label;
    private final double min, max;
    private final DoubleConsumer setter;
    private final DoubleFunction<String> fmt;

    public ConfigSlider(int x, int y, int w, int h, String label, double min, double max, double cur,
                        DoubleFunction<String> fmt, DoubleConsumer setter) {
        super(x, y, w, h, Text.empty(), (cur - min) / (max - min));
        this.label = label;
        this.min = min;
        this.max = max;
        this.fmt = fmt;
        this.setter = setter;
        updateMessage();
    }

    @Override
    protected void updateMessage() {
        setMessage(Text.literal(label + ": " + fmt.apply(min + value * (max - min))));
    }

    @Override
    protected void applyValue() {
        setter.accept(min + value * (max - min));
    }

    @Override
    public void onRelease(double mouseX, double mouseY) {
        super.onRelease(mouseX, mouseY);
        Config.I.save();
    }
}
