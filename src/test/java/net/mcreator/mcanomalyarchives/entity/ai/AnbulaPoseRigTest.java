package net.mcreator.mcanomalyarchives.entity.ai;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class AnbulaPoseRigTest {
    @Test void torsoBottomAlwaysMeetsLegRootsDuringAllActions() {
        for(int action=1;action<=13;action++) for(int t=0;t<40;t++) {
            var pose=AnbulaMotion.sample(action,t);
            var origin=AnbulaPoseRig.aroundHip(0,0,0,pose.lean(),pose.twist(),pose.crouch());
            // PlayerModel torso extends 12 pixels from its shoulder origin; evaluate its actual rotated bottom.
            double x=12*Math.sin(pose.lean())*Math.sin(pose.twist());
            double y=12*Math.cos(pose.lean());
            double z=12*Math.sin(pose.lean())*Math.cos(pose.twist());
            assertEquals(0,origin.x()+x,.00001,"hip X");
            assertEquals(12+pose.crouch(),origin.y()+y,.00001,"hip Y");
            assertEquals(0,origin.z()+z,.00001,"hip Z");
        }
    }
    @Test void shouldersRemainRigidlyAttachedWhileTwisting() {
        for(float lean:new float[]{-.3f,0,.45f}) for(float twist:new float[]{-.85f,0,.85f}) {
            var l=AnbulaPoseRig.aroundHip(5,2.5f,0,lean,twist,3);
            var r=AnbulaPoseRig.aroundHip(-5,2.5f,0,lean,twist,3);
            double distance=Math.sqrt(Math.pow(l.x()-r.x(),2)+Math.pow(l.y()-r.y(),2)+Math.pow(l.z()-r.z(),2));
            assertEquals(10,distance,.00001);
        }
    }
    @Test void mirroredUpperBodyKeepsTheSameHipAndHeight() {
        var right=AnbulaPoseRig.aroundHip(5,2,0,.3f,.4f,2);
        var left=AnbulaPoseRig.aroundHip(-5,2,0,.3f,-.4f,2);
        assertEquals(-right.x(),left.x(),.00001);
        assertEquals(right.y(),left.y(),.00001);
        assertEquals(right.z(),left.z(),.00001);
    }
}
