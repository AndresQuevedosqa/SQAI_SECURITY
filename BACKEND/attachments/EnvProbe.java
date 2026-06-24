public class EnvProbe {
    public static void main(String[] args) {
        String value = System.getenv("STRATEGY_ATTACHMENTS_STORAGE_PATH");
        if (value == null) {
            System.out.println("STRATEGY_ATTACHMENTS_STORAGE_PATH=<null>");
            System.exit(2);
        }
        System.out.println("STRATEGY_ATTACHMENTS_STORAGE_PATH=" + value);
    }
}
