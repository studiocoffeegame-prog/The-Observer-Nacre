package net.mcreator.theobserver.client.renderer;

import net.minecraft.resources.Identifier;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.HumanoidModel;

import net.mcreator.theobserver.entity.ObserverEntity;

public class ObserverRenderer extends HumanoidMobRenderer<ObserverEntity, ObserverRenderer.State, HumanoidModel<ObserverRenderer.State>> {
	public static final class State extends HumanoidRenderState { Identifier texture; boolean replay,speaking; String clip; float clipTime,shape; }
	private final Identifier entityTexture = Identifier.parse("the_observer:textures/entities/observer_receiver.png");

    private static final Identifier[] FORMS={
        Identifier.parse("the_observer:textures/entities/observer_estran.png"),
        Identifier.parse("the_observer:textures/entities/observer_abysses.png")};
	public ObserverRenderer(EntityRendererProvider.Context context) {
		super(context, new ReceiverModel(context.bakeLayer(ReceiverModel.LAYER)), 0.5f);
		this.addLayer(new HumanoidArmorLayer(this, ArmorModelSet.bake(ModelLayers.PLAYER_ARMOR, context.getModelSet(), HumanoidModel::new), context.getEquipmentRenderer()));
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(ObserverEntity entity, State state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
        state.texture=entityTexture;
        int form=entity.form();
        state.shape=entity.shape(partialTicks);
        if(form>0)state.texture=FORMS[form-1];
        Identifier generated=net.mcreator.theobserver.client.RelayMedia.texture(form);
        if(generated!=null)state.texture=generated;
        int owner=entity.appearanceOwner();
        state.replay=owner>0;
        state.clip=entity.clipName();
        state.speaking=net.mcreator.theobserver.client.RelayMedia.speaking(entity.getId());
        state.clipTime=entity.clipSeconds(partialTicks);
        var mc=net.minecraft.client.Minecraft.getInstance();
        if(owner>0 && entity.level().getEntity(owner) instanceof net.minecraft.client.player.AbstractClientPlayer p)
            state.texture=p.getSkin().body().texturePath();
        if(mc.player!=null && owner == -mc.player.getId() && net.mcreator.theobserver.client.MaskTexture.isAvailable())
            state.texture=net.mcreator.theobserver.client.MaskTexture.ID;
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return state.texture;
	}
}