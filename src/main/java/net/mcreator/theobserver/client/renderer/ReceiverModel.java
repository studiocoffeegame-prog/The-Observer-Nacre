package net.mcreator.theobserver.client.renderer;

import java.util.Map;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.resources.Identifier;

public final class ReceiverModel extends HumanoidModel<ObserverRenderer.State> {
    public static final ModelLayerLocation LAYER=new ModelLayerLocation(Identifier.fromNamespaceAndPath("the_observer","receiver"),"main");
    private final ModelPart upper,lower,antenna,hem,collar,keel,fin,prongs;
    private final Map<String,ModelPart> rig;
    private final JointClips clips=new JointClips();

    public ReceiverModel(ModelPart root){
        super(root);
        upper=head.getChild("upper_lid");lower=head.getChild("lower_lid");antenna=head.getChild("antenna");
        hem=body.getChild("hem");collar=body.getChild("collar");
        keel=body.getChild("keel");fin=head.getChild("fin");prongs=leftArm.getChild("prongs");
        rig=Map.of("head",head,"body",body,"right_arm",rightArm,"left_arm",leftArm,
                "upper_lid",upper,"lower_lid",lower,"antenna",antenna,"hem",hem);
    }
    public static LayerDefinition layer(){
        var mesh=HumanoidModel.createMesh(CubeDeformation.NONE,0);
        var head=mesh.getRoot().getChild("head");
        head.addOrReplaceChild("upper_lid",CubeListBuilder.create().texOffs(32,0).addBox(-4.5f,-1,-2.4f,9,1,3),
                PartPose.offset(0,-6.6f,-3.35f));
        head.addOrReplaceChild("lower_lid",CubeListBuilder.create().texOffs(32,9).addBox(-4.5f,0,-2.1f,9,1,3),
                PartPose.offset(0,-1.35f,-3.4f));
        head.addOrReplaceChild("antenna",CubeListBuilder.create().texOffs(32,0).addBox(-.5f,-6,0,1,6,1)
                .texOffs(43,4).addBox(-1,-6.5f,-.25f,2,1,2),PartPose.offset(3,-7.5f,2));
        var body=mesh.getRoot().getChild("body");
        body.addOrReplaceChild("collar",CubeListBuilder.create().texOffs(0,32).addBox(-4.5f,-1,-2.75f,9,3,5),
                PartPose.ZERO);
        body.addOrReplaceChild("hem",CubeListBuilder.create().texOffs(0,32).addBox(-4.5f,0,0,9,9,1),
                PartPose.offset(0,9.5f,2));
        body.addOrReplaceChild("keel",CubeListBuilder.create().texOffs(0,36).addBox(-1,0,0,2,11,2)
                .texOffs(0,32).addBox(-5,1,0,10,1,1).texOffs(0,32).addBox(-4,4,0,8,1,1),
                PartPose.offset(0,0,-3));
        head.addOrReplaceChild("fin",CubeListBuilder.create().texOffs(32,32).addBox(0,-6,0,1,7,3)
                .texOffs(32,32).addBox(-2,-3,1,2,4,2),PartPose.offset(-3,-7,1));
        mesh.getRoot().getChild("left_arm").addOrReplaceChild("prongs",CubeListBuilder.create()
                .texOffs(0,36).addBox(-1,0,-1,1,4,1).texOffs(0,36).addBox(1,0,0,1,5,1),PartPose.offset(0,9,0));
        return LayerDefinition.create(mesh,64,64);
    }
    @Override public void setupAnim(ObserverRenderer.State state){
        super.setupAnim(state);
        boolean boss=!state.replay;
        keel.visible=fin.visible=prongs.visible=upper.visible=lower.visible=antenna.visible=hem.visible=collar.visible=boss;
        hat.visible=state.replay;
        if(!boss){head.xScale=head.yScale=body.xScale=leftArm.yScale=1;return;}
        float time=state.clipTime;
        String clip=state.clip;
        if(clip.equals("apparition") && time>=1.6f){clip="veille";time-=1.6f;}
        if(clip.equals("reponse") && time>=1.2f){clip="ecoute";time-=1.2f;}
        float form=state.shape;
        fin.yScale=.52f+.31f*form;leftArm.yScale=1.07f+.08f*form;
        head.xScale=1.07f-.045f*form;head.yScale=.92f+.08f*form;
        body.xScale=.91f;keel.zScale=.8f+.23f*form;
        clips.apply(clip,time,rig);
        if(state.speaking)lower.xRot+=.12f*(1+(float)Math.sin(state.ageInTicks*.65));
        if(state.walkAnimationSpeed>.02f)clips.apply(state.walkAnimationSpeed>.55f?"course":"marche",state.walkAnimationPos*.12f,rig);
        head.zRot+=(float)Math.sin(state.ageInTicks*.038+form)*(.032f+.017f*form);
    }
}
