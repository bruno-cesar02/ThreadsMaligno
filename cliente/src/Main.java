import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.util.Arrays;
import java.util.Random;

public class Main
{
    public static Parceiro conectarServidor(String ip, int porta) throws Exception
    {
        try
        {
            Socket conexao = new Socket(ip, porta);
            ObjectOutputStream transmissor = new ObjectOutputStream(conexao.getOutputStream());
            transmissor.flush();
            ObjectInputStream receptor = new ObjectInputStream(conexao.getInputStream());
            return new Parceiro(conexao, receptor, transmissor);
        }
        catch (Exception e)
        {
            throw new Exception("Não foi possível conectar ao servidor " + ip + ":" + porta + " -> " + e.getMessage(), e);
        }
    }

    public static void printarParteDoVetor(int inicio, int fim, byte[] vetor) throws Exception
    {
        if (vetor == null)
        {
            throw new Exception("Nenhum vetor foi gerado ainda.");
        }

        if (inicio < 1 || fim < inicio || fim > vetor.length)
        {
            throw new Exception("Intervalo inválido. Informe valores entre 1 e " + vetor.length + " com início <= fim.");
        }

        System.out.print("[");
        for (int i = inicio - 1; i < fim; i++)
        {
            System.out.print(vetor[i]);
            if (i < fim - 1)
            {
                System.out.print(", ");
            }
        }
        System.out.println("]");
    }

    public static void completarVetorAutomaticamente(byte[] vetor)
    {
        Random gerador = new Random();
        gerador.nextBytes(vetor);
    }

    private static boolean tentarLerModoComPercentuais(String[] args)
    {
        if (args.length < 3 || args.length % 3 != 0)
        {
            return false;
        }

        // Verifica se o 3º argumento (índice 2) é um número (percentual) e não um IP
        try
        {
            Double.parseDouble(args[2]);
            return true;
        }
        catch (NumberFormatException e)
        {
            return false;
        }
    }

    public static void main(String[] args)
    {
        String[] ips;
        int[] portas;
        double[] fracoes;
        boolean calibrado = false;

        try
        {
            if (tentarLerModoComPercentuais(args))
            {
                int qtdServidores = args.length / 3;
                ips = new String[qtdServidores];
                portas = new int[qtdServidores];
                fracoes = new double[qtdServidores];
                double somaPercentuais = 0.0;

                for (int i = 0; i < qtdServidores; i++)
                {
                    ips[i] = args[i * 3];
                    portas[i] = Integer.parseInt(args[i * 3 + 1]);
                    double perc = Double.parseDouble(args[i * 3 + 2]);

                    if (portas[i] <= 0 || portas[i] > 65535)
                    {
                        throw new Exception("Porta inválida para o servidor " + ips[i] + ": " + portas[i]);
                    }
                    if (perc <= 0)
                    {
                        throw new Exception("Percentual deve ser maior que zero para o servidor " + ips[i]);
                    }

                    fracoes[i] = perc / 100.0;
                    somaPercentuais += perc;
                }

                if (Math.abs(somaPercentuais - 100.0) > 0.001)
                {
                    throw new Exception("Os percentuais informados somam " + somaPercentuais + "%, mas devem somar exatamente 100%.");
                }

                calibrado = true;
                LogCliente.info("Cliente iniciado com " + qtdServidores + " servidor(es) e percentuais manuais.");
            }
            else if (args.length >= 2 && args.length % 2 == 0)
            {
                int qtdServidores = args.length / 2;
                ips = new String[qtdServidores];
                portas = new int[qtdServidores];
                fracoes = new double[qtdServidores];
                Arrays.fill(fracoes, 1.0 / qtdServidores);

                for (int i = 0; i < qtdServidores; i++)
                {
                    ips[i] = args[i * 2];
                    portas[i] = Integer.parseInt(args[i * 2 + 1]);

                    if (portas[i] <= 0 || portas[i] > 65535)
                    {
                        throw new Exception("Porta inválida para o servidor " + ips[i] + ": " + portas[i]);
                    }
                }

                LogCliente.info("Cliente iniciado com " + qtdServidores + " servidor(es) em divisão igualitária (use a opção de calibragem no menu).");
            }
            else
            {
                System.err.println("Uso inválido.");
                System.err.println("  Modo calibrável: java Main <IP1> <PORTA1> [<IP2> <PORTA2> ...]");
                System.err.println("  Modo percentual: java Main <IP1> <PORTA1> <PERC1> [<IP2> <PORTA2> <PERC2> ...]");
                return;
            }
        }
        catch (Exception e)
        {
            System.err.println("Erro nos argumentos de inicialização: " + e.getMessage());
            return;
        }

        byte[] vetor = null;
        byte[] vetorOrdenado = null;
        OrdenadorDistribuido.MetricasExecucao ultimasMetricas = null;
        Calibrador.ResultadoCalibragem ultimaCalibragem = null;

        boolean executando = true;
        while (executando)
        {
            System.out.println("\n================ MENU CLIENTE DISTRIBUÍDO ================");
            System.out.println("Servidores configurados: " + ips.length + (calibrado ? " [Pesos calibrados/definidos]" : " [Pesos iguais - não calibrado]"));
            System.out.println("1 - Gerar novo vetor");
            System.out.println("2 - Calibrar máquinas");
            System.out.println("3 - Ordenar vetor de forma distribuída");
            System.out.println("4 - Mostrar um trecho do vetor");
            System.out.println("5 - Mostrar tempos");
            System.out.println("6 - Sair");
            System.out.print("Escolha uma opção: ");

            int opcao;
            try
            {
                opcao = Teclado.getUmInt();
            }
            catch (Exception e)
            {
                System.err.println("Entrada inválida. Digite o número da opção desejada.");
                continue;
            }

            switch (opcao)
            {
                case 1:
                    try
                    {
                        System.out.print("Informe o tamanho do vetor (ex: 10000000): ");
                        int tamanho = Teclado.getUmInt();
                        if (tamanho <= 0)
                        {
                            System.err.println("O tamanho do vetor deve ser maior que zero.");
                            break;
                        }

                        vetor = new byte[tamanho];
                        vetorOrdenado = null;
                        ultimasMetricas = null;

                        System.out.print("Deseja preencher automaticamente com bytes aleatórios? (s/N): ");
                        char resp = Character.toLowerCase(Teclado.getUmChar());

                        if (resp == 's')
                        {
                            completarVetorAutomaticamente(vetor);
                            LogCliente.info("Vetor aleatório de " + tamanho + " bytes gerado em memória.");
                        }
                        else
                        {
                            for (int i = 0; i < tamanho; i++)
                            {
                                System.out.print("Insira o " + (i + 1) + "º valor (-128 a 127): ");
                                vetor[i] = Teclado.getUmByte();
                            }
                            LogCliente.info("Vetor manual de " + tamanho + " bytes preenchido.");
                        }
                    }
                    catch (OutOfMemoryError oom)
                    {
                        vetor = null;
                        System.err.println("Memória insuficiente na JVM para alocar este vetor. Execute com -Xmx maior.");
                    }
                    catch (Exception e)
                    {
                        System.err.println("Erro ao gerar vetor: " + e.getMessage());
                    }
                    break;

                case 2:
                    try
                    {
                        System.out.print("Informe o tamanho da amostra de calibragem (recomendado: 1000000 a 5000000): ");
                        int tamanhoAmostra = Teclado.getUmInt();
                        ultimaCalibragem = Calibrador.calibrar(ips, portas, tamanhoAmostra);
                        fracoes = ultimaCalibragem.getFracoes();
                        calibrado = true;

                        System.out.println("\n--- Resultado da Calibragem ---");
                        for (int i = 0; i < ips.length; i++)
                        {
                            System.out.printf("Servidor %s:%d -> Tempo: %.2f ms | Fração de carga: %.2f%%%n",
                                    ips[i], portas[i],
                                    ultimaCalibragem.getTemposServidoresNs()[i] / 1_000_000.0,
                                    fracoes[i] * 100.0);
                        }
                        System.out.printf("Tempo total da calibragem: %.2f ms%n", ultimaCalibragem.getTempoTotalCalibragemMs());
                    }
                    catch (Exception e)
                    {
                        System.err.println("Falha na calibragem: " + e.getMessage());
                    }
                    break;

                case 3:
                    if (vetor == null)
                    {
                        System.err.println("Gere um vetor primeiro (opção 1).");
                        break;
                    }

                    try
                    {
                        OrdenadorDistribuido.ResultadoOrdenacao resultado =
                                OrdenadorDistribuido.ordenar(vetor, ips, portas, fracoes);

                        vetorOrdenado = resultado.getVetorOrdenado();
                        ultimasMetricas = resultado.getMetricas();

                        System.out.println("\nOrdenação distribuída concluída com sucesso!");
                        System.out.printf("Tempo total: %.2f ms%n", ultimasMetricas.getTempoTotalMs());
                    }
                    catch (Exception e)
                    {
                        vetorOrdenado = null;
                        System.err.println("A ordenação distribuída falhou: " + e.getMessage());
                    }
                    break;

                case 4:
                    byte[] alvo = (vetorOrdenado != null) ? vetorOrdenado : vetor;
                    if (alvo == null)
                    {
                        System.err.println("Nenhum vetor disponível para exibição.");
                        break;
                    }

                    try
                    {
                        System.out.println("Exibindo vetor " + (vetorOrdenado != null ? "ORDENADO" : "ORIGINAL") + " (tamanho " + alvo.length + ").");
                        System.out.print("Índice inicial (1 a " + alvo.length + "): ");
                        int inicio = Teclado.getUmInt();
                        System.out.print("Índice final (" + inicio + " a " + alvo.length + "): ");
                        int fim = Teclado.getUmInt();
                        printarParteDoVetor(inicio, fim, alvo);
                    }
                    catch (Exception e)
                    {
                        System.err.println("Erro ao exibir trecho do vetor: " + e.getMessage());
                    }
                    break;

                case 5:
                    System.out.println("\n--- Métricas de Desempenho ---");
                    if (ultimaCalibragem != null)
                    {
                        System.out.printf("Última calibragem: %.2f ms%n", ultimaCalibragem.getTempoTotalCalibragemMs());
                    }
                    else
                    {
                        System.out.println("Calibragem: não executada nesta sessão.");
                    }

                    if (ultimasMetricas != null)
                    {
                        System.out.printf("Particionamento do vetor: %.2f ms%n", ultimasMetricas.getTempoParticionamentoMs());
                        System.out.printf("Envio + Ordenação inicial nos servidores: %.2f ms%n", ultimasMetricas.getTempoOrdenacaoRemotaMs());
                        System.out.printf("Merge distribuído + Retorno final: %.2f ms%n", ultimasMetricas.getTempoMergeDistribuidoMs());
                        System.out.printf("Tempo total da ordenação distribuída: %.2f ms%n", ultimasMetricas.getTempoTotalMs());
                    }
                    else
                    {
                        System.out.println("Ordenação distribuída: nenhuma execução concluída para o vetor atual.");
                    }
                    break;

                case 6:
                    executando = false;
                    LogCliente.info("Encerrando o cliente.");
                    break;

                default:
                    System.err.println("Opção inválida. Escolha um número entre 1 e 6.");
                    break;
            }
        }
    }
}
