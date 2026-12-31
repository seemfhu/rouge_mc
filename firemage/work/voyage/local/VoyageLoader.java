package io.embercrypt.client;

/** Client-only entry point for an optional, locally supplied renderer.
 * The complete mod takes priority when installed (including its deck ornament). */
final class VoyageLoader {
    // The isolated projection has no interactive travel state of its own.
    static boolean active, mistEnding=true;
    static int hold;
    static double sceneAge;
    static SkywakeFilm open(){
        try{
            String p="io.embercrypt.client.sail.";
            return new SkywakeFilm(Class.forName(p+"Projection"),Class.forName(p+"Deck"),
                    Class.forName(p+"Quality$Tier"),VoyageLoader.class);
        }catch(ReflectiveOperationException|LinkageError|RuntimeException e){
            System.getLogger("EmberCrypt").log(System.Logger.Level.WARNING,"Return projection unavailable",e);
            return null;
        }
    }
}
