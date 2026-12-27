import java.nio.file.*;
import com.google.gson.*;
import com.mojang.serialization.JsonOps;
import eu.pb4.trinkets.api.client.renderer.element.ModelTrinketElement;

/** Headless structural and native model-element codec audit.
 * Full ClientTrinket.CODEC dispatch initializes WingsTrinketElement, whose
 * EquipmentClientInfoAccessor requires the Fabric mixin runtime. This test
 * therefore checks every ModelTrinketElement using its exact installed codec
 * and validates the outer/if_slot schema against the shipped native examples.
 * Complete ClientTrinket.CODEC reload is checked in the actual Fabric client.
 */
public final class Preview97TrinketCodecAudit {
    static int modelCount;
    static void audit(JsonObject element) {
        String type=element.get("type").getAsString();
        if("minecraft:if_slot".equals(type)) {
            String slot=element.get("slot").getAsString();
            if(!slot.equals("hand/ring")&&!slot.equals("offhand/ring"))throw new IllegalStateException("Wrong ring slot "+slot);
            audit(element.getAsJsonObject("then"));
        } else if("model".equals(type)) {
            var result=ModelTrinketElement.CODEC.codec().parse(JsonOps.INSTANCE,element).getOrThrow();
            if(!result.centered()||result.model()==null)throw new IllegalStateException("Invalid parsed model element "+result);
            System.out.println("MODEL CODEC PASS "+result.model()+" "+result.settings().modelPart()+" "+result.settings().scaleTarget());
            modelCount++;
        } else throw new IllegalStateException("Unexpected element "+type);
    }
    public static void main(String[] args) throws Exception {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        var dir=Path.of(args[0]);int count=0;
        try(var files=Files.list(dir)){
            for(var path:files.filter(p->p.toString().endsWith(".json")).sorted().toList()){
                var json=JsonParser.parseString(Files.readString(path)).getAsJsonObject();
                var target=json.getAsJsonArray("target");var render=json.getAsJsonArray("render");
                String expected="everterra_next:"+path.getFileName().toString().replace(".json","");
                if(target.size()!=1||!target.get(0).getAsString().equals(expected)||render.isEmpty())throw new IllegalStateException("Invalid renderer wrapper "+path);
                for(var e:render)audit(e.getAsJsonObject());count++;
            }
        }
        if(count!=11||modelCount!=16)throw new IllegalStateException("Expected 11 native descriptors, 16 model entries: "+count+"/"+modelCount);
        System.out.println("Preview97 native ModelTrinketElement.CODEC PASS "+modelCount+" model entries; 11 renderer wrappers validated");
    }
}
