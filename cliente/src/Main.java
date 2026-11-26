import java.util.Random;

public class Main {
    public static void printarParteDoVetor (int inicio , int fim, byte[] vetor) throws Exception{
        if (inicio < 1 || fim < inicio || fim > vetor.length){
            throw new Exception("Anta, o ta pondo valores erraos a orde em o inicio e o fim deagraçaaaaaaaaaaaaa");
        }
        System.out.print("[");
        for(int i = inicio - 1; i < fim; i++ ){
            System.out.print(vetor[i]);

            if (i < fim - 1) {
                System.out.print(", ");
            }
        }
        System.out.println("]");
    }

    public static void main(String[] args) {
        // Com apenas um processador, usa uma tarefa para evitar divisao por zero.
        if (args.length < 2 || args.length % 2 == 1){
            System.err.println(" Faltou argumentos, padrão: Java Main.java PortaServidor 000.000.0.0(IP) ");
            return;
        }
        int thread_disponiveis = Math.max(1, Runtime.getRuntime().availableProcessors() - 1);
        byte[] vetor;
        byte[] vetor_ordenado = null;
        int tamanho_do_vetor = 0;
        char resposta = 'N' ;
        Random gerador = new Random();
        boolean trocar_vetor = true;
        int num_ports = args.length / 2 + 1;
        String[] IPs = new String[num_ports];
        String[] Ports = new String[num_ports];

        for (int i = 0 ; i < (args.length / 2) + 1 ; i++ ){
            Ports[i] = args[i * 2];
            IPs[i] = args[(i * 2) + 1];
        }

        while (trocar_vetor) {
            vetor_ordenado = null;
            double tempo = -1;
            System.out.println("Quantos numeros deseja adicionar ao vetor");
            try {
                tamanho_do_vetor = Teclado.getUmInt();
            } catch (Exception e) {
                System.err.println("Erro ao ler buffer: " + e);
            }

            vetor = new byte[tamanho_do_vetor];

            System.out.println("Deseja adicionar os valores automaticamente?(s/N)");
            try {
                resposta = Character.toLowerCase(Teclado.getUmChar());
            } catch (Exception e) {
                System.err.println("erro ao pegar a resposta");
            }
            if (Character.toLowerCase(resposta)  != 's') {
                try {
                    for (int i = 0; i < tamanho_do_vetor; i++) {
                        System.out.println("Insira o " + (i + 1) + "º numero:");
                        vetor[i] = Teclado.getUmByte();

                    }
                } catch (Exception e) {
                    System.err.println("erro deve colocar uma numero que caiba em um byte");
                }

            } else {
                for (int i = 0; i < tamanho_do_vetor; i++) {
                    vetor[i] = (byte) (gerador.nextInt(256) - 128);
                }
                System.out.println("Vetor de bytes aleatórios montado");
            }

            boolean manter_vetor = true;
            while (manter_vetor) {
                System.out.println("\nO que deseja fazer agora?");
                System.out.println("1 - Organizar com paralelismo");
                System.out.println("2 - Mostrar um pedaço do vetor");
                System.out.println("3 - Montar outro vetor");
                System.out.println("4 - Sair");
                System.out.println("5 - Mostrar tempos");
                System.out.print("Escolha uma opção: ");

                byte opcao;
                try {
                    opcao = Teclado.getUmByte();
                } catch (Exception e) {
                    System.err.println("A entrada PRECISA SER UM BYTE O ANTA DO CARALHO");
                    return;
                }
                switch (opcao) {
                    case ((byte) (1)):

                    case ((byte) (2)):
                        System.out.println("Entre dois valores, de onde começa a onde termina de buscar");
                        try {
                            int inicio = Teclado.getUmInt();
                            int fim = Teclado.getUmInt();
                            if (vetor_ordenado == null) {
                                printarParteDoVetor(inicio, fim, vetor);
                            }
                            else {
                                printarParteDoVetor(inicio,fim,vetor_ordenado);
                            }
                        } catch (Exception e){
                            System.err.println("Tem que ser dois INT POSITIVOS SEU ANIMAL:" + e);
                        }
                        break;

                    case ((byte) (3)):
                        manter_vetor = false;
                        break;

                    case ((byte) (4)):
                        manter_vetor = false;
                        trocar_vetor = false;
                        break;

                    case ((byte) (5)):
                        if (tempoSemParalelismo < 0)
                            System.out.println("A opcao 1 ainda nao foi executada neste vetor.");
                        else
                            System.out.printf("Tempo da opcao 1: %.3f ms%n", tempoSemParalelismo);

                        if (tempoComParalelismo < 0)
                            System.out.println("A opcao 2 ainda nao foi executada neste vetor.");
                        else
                            System.out.printf("Tempo da opcao 2: %.3f ms%n", tempoComParalelismo);
                        break;
                    default:
                        System.err.println("POHA ANTA OS NUMEROS ESTÃO ESCRITOS E VOCÊ ERRA, BURRO");
                        break;
                }
            }
        }
    }
}
