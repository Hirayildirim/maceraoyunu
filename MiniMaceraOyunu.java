import java.util.*;

// AĞAÇ YAPISI (Diyalog Yönetimi)
// Bu sınıflar, NPC'lerle yapılan konuşmaların akışını yönetir (Composition).

//ConversationNode: Bir diyalogdaki aşamayı (metin ve seçenekler) temsil eder.
class ConversationNode {
    private String text;
    private List<ConversationChoice> choices;

    public ConversationNode(String text, List<ConversationChoice> choices) {
        this.text = text;
        this.choices = choices != null ? choices : Collections.emptyList();
    }

    public String getText() { return text; }
    public List<ConversationChoice> getChoices() { return choices; }
}

//Bir diyalog aşamasından diğerine geçişi sağlayan oyuncu seçimini temsil eder.

class ConversationChoice {
    private String choiceText;
    private ConversationNode nextNode;

    public ConversationChoice(String choiceText, ConversationNode nextNode) {
        this.choiceText = choiceText;
        this.nextNode = nextNode;
    }

    public String getChoiceText() { return choiceText; }
}

// 1. Eşya Sınıfları 

// Item: Tüm eşyaların soyut üst sınıfı.

abstract class Item {
    protected String id;
    protected String name;
    protected String description;

    public Item(String id, String name, String description) {
        this.id = id;
        this.name = name;
        this.description = description;
    }

    /** Eşya kullanıldığında yapılacak işlemi alt sınıflar tanımlar. */
    public abstract void onUse(Player p, GameEngine ctx);
    
    public String getName() { return name; }
}

class KeyItem extends Item {
    public KeyItem(String id, String name, String description) { super(id, name, description); }
    @Override
    public void onUse(Player p, GameEngine ctx) {
        System.out.println("Anahtar ('" + name + "') kullanildi. Kilidi acmak icin dogru kapiyi bulmalisin!");
    }
}
// PotionItem: İksir eşya türü. Can puanı verir.

class PotionItem extends Item {
    private int healthBoost;
    public PotionItem(String id, String name, String description, int healthBoost) {
        super(id, name, description);
        this.healthBoost = healthBoost;
    }
    @Override
    public void onUse(Player p, GameEngine ctx) {
        // İksir kullanım mantığı : Canı artır ve envanterden kaldır.
        p.setHp(p.getHp() + healthBoost);
        System.out.println("Can iksiri kullanildi. Canin " + healthBoost + " artti. Yeni Can: " + p.getHp());
        p.getInventory().remove(this);
    }
}

class WeaponItem extends Item {
    public WeaponItem(String id, String name, String description) { super(id, name, description); }
    @Override
    public void onUse(Player p, GameEngine ctx) {
        System.out.println(this.name + " kusanildi. Saldiri gucun artti.");
    }
}

// 2. Karakter Sınıfları (Kalıtım)

// NPC: Karakterlerin temel üst sınıfı.
 
class NPC {
    protected String name;
    public NPC(String name) { this.name = name; }
    public String getName() { return name; }
    
    public void respondToTalk() {
        // Varsayılan konuşma tepkisi.
        System.out.println(name + ": Merhaba, konusmaya hazirim.");
    }
}

class FriendlyNPC extends NPC {
    private ConversationNode currentNode;

    public FriendlyNPC(String name) {
        super(name);
        // Diyalog ağacı burada kurulur.
        ConversationNode endNode = new ConversationNode("Yardimci olabilecegim baska bir sey yok. Iyi sanslar!", Collections.emptyList());
        ConversationNode questInfoNode = new ConversationNode("Gorev: 'Kirmizi anahtar'i bul ve 'Cikis Kapisi'na ulas!", Arrays.asList(
            new ConversationChoice("Pekala, tesekkurler.", endNode)
        ));
        ConversationChoice choiceA = new ConversationChoice("1. Gorev nedir?", questInfoNode);
        ConversationChoice choiceB = new ConversationChoice("2. Sag ol, gidiyorum.", endNode);
        
        this.currentNode = new ConversationNode(
            "Macera icin sana bir ipucu verebilirim: 'Kirmizi anahtar, dogudaki kapi icin onemli!' Ne yapmak istersin?", 
            Arrays.asList(choiceA, choiceB)
        );
    }

    @Override
    public void respondToTalk() {
        // NPC konuşma tepkisini geçersiz kılar (Override)
        System.out.println("\n--- " + name + " ile Diyalog ---");
        System.out.println(currentNode.getText());
        for (ConversationChoice choice : currentNode.getChoices()) {
            System.out.println("- " + choice.getChoiceText());
        }
        System.out.println("---------------------------------");
    }
}
//EnemyNPC: Oyuncuya saldırabilen düşman karakter.
class EnemyNPC extends NPC {
    private int damage;// Düşmanın verdiği hasar miktarı.
    public EnemyNPC(String name, int damage) {
        super(name);
        this.damage = damage;
    }
    //Oyuncuya hasar verir.
    public void attack(Player p) {
        if (p != null) {
            p.setHp(p.getHp() - damage);
            System.out.println(getName() + " saldirdi ve " + damage + " hasar verdi. Kalan Can: " + p.getHp());
        }
    }
    @Override
    public void respondToTalk() {
        // Konuşma tepkisini düşmanca bir tehdit ile geçersiz kılar.
        System.out.println(getName() + ": Yoldan cekil, yoksa saldiririm!");
    }
}

// 3. Oda Sınıfları (Kalıtım ve Polimorfizm)

//Room: Oda bilgilerini ve bağlantılarını tutan ana sınıf.

class Room {
    private String id;
    private String name;
    private String description;
    private Map<String, Room> exits;// Odalar arası bağlantılar (north/south/east/west anahtarları kullanılır).
    private List<Item> items;
    private List<NPC> npcs;

    public Room(String id, String name, String description) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.exits = new HashMap<>();
        this.items = new ArrayList<>();
        this.npcs = new ArrayList<>();
    }

    public void connect(String direction, Room neighbor) { exits.put(direction.toLowerCase(), neighbor); }
    
    /** Çıkışı ararken gelen yönü küçük harfe çevirir ve boşluklardan temizler. */
    public Room getExit(String direction) { 
        if (direction == null) return null;
        return exits.get(direction.trim().toLowerCase()); 
    }
    
    public void addItem(Item item) { items.add(item); }
    public void addNPC(NPC npc) { npcs.add(npc); }

    /** Odadaki eşyayı küçük harfe çevrilmiş ve boşlukları temizlenmiş ada göre bulur . */
    public Item getItem(String name) {
        if (name == null) return null;
        String normalizedName = name.trim().toLowerCase();
        
        for (Item item : items) {
            if (item.getName() != null && item.getName().trim().toLowerCase().equals(normalizedName)) {
                return item;
            }
        }
        return null;
    }

    /** Odadaki NPC'yi küçük harfe çevrilmiş ve boşlukları temizlenmiş ada göre bulur. */
    public NPC getNPC(String name) {
        if (name == null) return null;
        String normalizedName = name.trim().toLowerCase();
        
        for (NPC npc : npcs) {
            if (npc.getName() != null && npc.getName().trim().toLowerCase().equals(normalizedName)) {
                return npc;
            }
        }
        return null;
    }

    /** Odanın detaylı açıklamasını ekrana yazar. */
    public void describe() {
        System.out.println("\n=== Şu anda bulunduğun yer: " + name + " ===");
        System.out.println(description);
        System.out.print("Çıkışlar: " + (exits.isEmpty() ? "yok" : String.join(", ", exits.keySet()))); System.out.println();
        System.out.print("Eşyalar: " + (items.isEmpty() ? "yok" : getNames(items))); System.out.println();
        System.out.print("Karakterler: " + (npcs.isEmpty() ? "yok" : getNames(npcs))); System.out.println();
    }
    // Listelerin isimlerini virgülle ayrılmış string olarak döndürmek için yardımcı metot.
    private String getNames(List<?> list) {
        List<String> names = new ArrayList<>();
        for (Object obj : list) {
            if (obj instanceof Item) names.add(((Item) obj).getName());
            else if (obj instanceof NPC) names.add(((NPC) obj).getName());
        }
        return String.join(", ", names);
    }
    
    public String getName() { return name; }
    public List<Item> getItems() { return items; }
    public Map<String, Room> getExits() { return exits; }
    public List<NPC> getNpcs() { return npcs; }
    
    /** Oyuncu odaya girdiğinde çalışır . */
    public void onEnter(Player p) { }
}


 //TrapRoom: Oyuncu girdiğinde can kaybeder.
class TrapRoom extends Room {
    private int damageAmount;

    public TrapRoom(String id, String name, String description, int damage) {
        super(id, name, description);
        this.damageAmount = damage;
    }

    @Override
    public void onEnter(Player p) {
        System.out.println("\n!!! TUZAK !!! Zeminden cikan sivri uclar sana " + damageAmount + " hasar verdi!");
        p.setHp(p.getHp() - damageAmount);
        p.inventoryText();
    }
}

// 4. Oyuncu Sınıfı

class Player {
    private Room currentRoom;
    private List<Item> inventory;
    private int hp;

    public Player(Room startingRoom) {
        this.currentRoom = startingRoom;
        this.inventory = new ArrayList<>();
        this.hp = 100;
    }

    /** Oyuncuyu belirtilen yöne hareket ettirir. */
    public void move(String direction, GameEngine ctx) {
        Room nextRoom = currentRoom.getExit(direction);
        
        if (nextRoom != null) {
            currentRoom = nextRoom;
            currentRoom.onEnter(this); // Polimorfik çağrı
            currentRoom.describe();
        } else {
            System.out.println("Bu yonde cikis yok. Mevcut cikislar: " + currentRoom.getExits().keySet());
        }
    }

    /** Odadaki eşyayı alır. */
    public void take(String itemName, GameEngine ctx) {
        if (itemName == null || itemName.isEmpty()) {
            System.out.println("Neyi alacaksin? (take [esya adi])");
            return;
        }
        
        Item itemToTake = currentRoom.getItem(itemName);
        
        if (itemToTake != null) {
            currentRoom.getItems().remove(itemToTake);
            inventory.add(itemToTake);
            System.out.println(itemToTake.getName() + " adli esyayi aldin.");
        } else {
            System.out.println("Boyle bir esya bulunmuyor. Mevcut esyalar: " + getItemNames(currentRoom.getItems()));
        }
    }

    /** Envanterdeki eşyayı kullanır. */
    public void use(String itemName, GameEngine ctx) {
        if (itemName == null || itemName.isEmpty()) { System.out.println("Neyi kullanacaksin? (use [esya adi])"); return; }
        
        String normalizedName = itemName.trim().toLowerCase();
        Item itemToUse = null;
        
        for (Item item : inventory) {
            if (item.getName().trim().toLowerCase().equals(normalizedName)) {
                itemToUse = item;
                break;
            }
        }
        
        if (itemToUse != null) {
            itemToUse.onUse(this, ctx); // Polimorfik çağrı
        } else {
            System.out.println("Bu esya sende yok. Envanter: " + getItemNames(inventory));
        }
    }

    // Listelerin isimlerini string olarak döndüren yardımcı metot.
    private String getItemNames(List<Item> items) {
        List<String> names = new ArrayList<>();
        for (Item i : items) names.add(i.getName());
        return names.isEmpty() ? "yok" : String.join(", ", names);
    }

    /** Can ve envanter bilgisini ekrana yazdırır. */
    public void inventoryText() {
        System.out.print("Envanter (Can: " + hp + "): ");
        if (inventory.isEmpty()) System.out.println("Bos.");
        else {
            List<String> names = new ArrayList<>();
            for (Item i : inventory) names.add(i.getName());
            System.out.println(String.join(", ", names));
        }
    }

    public int getHp() { return hp; }
    public void setHp(int hp) { this.hp = hp; }
    public Room getCurrentRoom() { return currentRoom; }
    public List<Item> getInventory() { return inventory; }
}

// 5. Oyun Motoru

/**
 * GameEngine: Oyunun ana akışını yönetir.
 */
class GameEngine {
    private Player player;
    private Scanner scanner;
    private enum GameState { INIT, RUNNING, END }
    private GameState state;

    public GameEngine() {
        this.scanner = new Scanner(System.in);
        this.state = GameState.INIT;
    }

    public void initGame() {
        // 6 Oda
        Room salon = new Room("r1", "Salon", "Genis bir salon. Kirmizi bir kapi dikkatini cekiyor.");
        Room mutfak = new Room("r2", "Mutfak", "Kirli tabaklarla dolu bir mutfak.");
        Room silahOdasi = new Room("r3", "Silah Odasi", "Duvarlarda kiliclar asili.");
        Room koridor = new Room("r4", "Uzun Koridor", "Los bir koridor.");
        Room cikis = new Room("r5", "Cikis Kapisi", "Oyunun sonu!");
        TrapRoom tuzakOdasi = new TrapRoom("r6", "Tuzakli Gecit", "Yere sacilmis kirik cam parcalari var.", 25);
        
        // Bağlantılar: İngilizce yön anahtarları kullanılarak hatalar önlenmiştir
        salon.connect("east", silahOdasi); salon.connect("south", mutfak);
        mutfak.connect("north", salon); mutfak.connect("west", tuzakOdasi);
        tuzakOdasi.connect("east", mutfak);
        silahOdasi.connect("west", salon); silahOdasi.connect("north", koridor);
        koridor.connect("south", silahOdasi); koridor.connect("west", cikis);
        cikis.connect("east", koridor);

        // Eşyalar: Adlar komutlarla tam eşleşme için ASCII güvenli tutulmuştur
        salon.addItem(new KeyItem("k1", "kirmizi anahtar", "Kirmizi kapi kilidini acar.")); 
        mutfak.addItem(new PotionItem("p1", "can iksiri", "Can puani verir.", 20));
        silahOdasi.addItem(new WeaponItem("w1", "kilic", "Guclu bir kilic."));

        // NPC'ler
        salon.addNPC(new FriendlyNPC("Muhafiz"));
        koridor.addNPC(new EnemyNPC("Dev Orumcek", 15));

        player = new Player(salon);
        state = GameState.RUNNING;
    }

    public void runGame() {
        System.out.println("\nOyun Basladi. 'help' yazarak komutlari gorebilirsin.");
        player.getCurrentRoom().describe();

        while (state == GameState.RUNNING && player.getHp() > 0) {
            System.out.print("\n> ");
            String fullCommand = scanner.nextLine().trim();
            if (fullCommand.isEmpty()) continue; 
            
            // Komutu parçala ve küçük harfe çevir.
            String[] parts = fullCommand.toLowerCase().split(" ", 2);
            String command = parts[0];
            String argument = parts.length > 1 ? parts[1].trim() : "";

            processCommand(command, argument);
            // Oyun bitiş koşulları kontrolü
            if (player.getHp() <= 0) {
                System.out.println("\n*** Canin bitti. Oyun Bitti! ***");
                state = GameState.END;
            } else if (player.getCurrentRoom().getName().equals("Cikis Kapisi")) {
                System.out.println("\n*** Tebrikler! Oyunu basariyla tamamladin! ***");
                state = GameState.END;
            }
        }
        System.out.println("\n=== Oyun Sonu Ozeti ===");
        player.inventoryText();
    }

    private void processCommand(String command, String argument) {
        try {
            switch (command) {
                case "look": player.getCurrentRoom().describe(); break;
                case "go":
                    if (!argument.isEmpty()) player.move(argument, this);
                    else System.out.println("Hangi yone? (go north/south/east/west)");
                    break;
                case "take":
                    if (!argument.isEmpty()) player.take(argument, this);
                    else System.out.println("Neyi alacaksin? (take [esya adi])");
                    break;
                case "use":
                    if (!argument.isEmpty()) player.use(argument, this);
                    else System.out.println("Neyi kullanacaksin? (use [esya adi])");
                    break;
                case "talk": handleTalk(argument); break;
                case "inv": player.inventoryText(); break;
                case "help": showHelp(); break;
                case "quit": state = GameState.END; System.out.println("Oyundan cikiliyor..."); break;
                case "say": System.out.println("Sen: " + argument); break;
                default: System.out.println("Bilinmeyen komut."); break;
            }
        } catch (Exception e) {
            System.out.println("Hata olustu: Komut islenirken beklenmedik bir durum olustu.");
        }
    }

    private void handleTalk(String npcName) {
        NPC npc = player.getCurrentRoom().getNPC(npcName);
        if (npc != null) {
            npc.respondToTalk(); 
            
            if (npc instanceof EnemyNPC) {
                ((EnemyNPC) npc).attack(player);
            }
        } else {
            System.out.println("Boyle bir karakter bulunmuyor. Mevcut karakterler: " + getNPCNames(player.getCurrentRoom().getNpcs()));
        }
    }
    
    private String getNPCNames(List<NPC> npcs) {
        List<String> names = new ArrayList<>();
        for (NPC npc : npcs) names.add(npc.getName());
        return names.isEmpty() ? "yok" : String.join(", ", names);
    }

    private void showHelp() {
        System.out.println("\n--- Komut Listesi ---");
        System.out.println("look : Odanin aciklamasini tekrar gor.");
        System.out.println("go [yon] : Yon belirt (north/south/east/west).");
        System.out.println("take [esya] : Odadaki esyayi al.");
        System.out.println("use [esya] : Envanterdeki esyayi kullan.");
        System.out.println("talk [karakter] : Karakterle konus.");
        System.out.println("inv : Envanterini ve canini goster.");
        System.out.println("say [metin] : Sadece konusmak icin kullanilir.");
        System.out.println("help : Bu listeyi gosterir.");
        System.out.println("quit : Oyunu sonlandir.");
        System.out.println("----------------------");
    }
}

public class MiniMaceraOyunu {
    public static void main(String[] args) {
        GameEngine engine = new GameEngine();
        System.out.println("=== Mini Macera Oyunu Basliyor ===");
        engine.initGame();
        engine.runGame();
    }
}