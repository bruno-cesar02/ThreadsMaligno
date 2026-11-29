import java.util.ArrayList;
import java.util.List;

public class OrdenadorDistribuido
{
    public static class MetricasExecucao
    {
        private double tempoParticionamentoMs;
        private double tempoOrdenacaoRemotaMs;
        private double tempoMergeDistribuidoMs;
        private double tempoTotalMs;

        public MetricasExecucao(double tempoParticionamentoMs, double tempoOrdenacaoRemotaMs, double tempoMergeDistribuidoMs, double tempoTotalMs)
        {
            this.tempoParticionamentoMs = tempoParticionamentoMs;
            this.tempoOrdenacaoRemotaMs = tempoOrdenacaoRemotaMs;
            this.tempoMergeDistribuidoMs = tempoMergeDistribuidoMs;
            this.tempoTotalMs = tempoTotalMs;
        }

        public double getTempoParticionamentoMs()
        {
            return this.tempoParticionamentoMs;
        }

        public double getTempoOrdenacaoRemotaMs()
        {
            return this.tempoOrdenacaoRemotaMs;
        }

        public double getTempoMergeDistribuidoMs()
        {
            return this.tempoMergeDistribuidoMs;
        }

        public double getTempoTotalMs()
        {
            return this.tempoTotalMs;
        }
    }

    public static class ResultadoOrdenacao
    {
        private byte[] vetorOrdenado;
        private MetricasExecucao metricas;

        public ResultadoOrdenacao(byte[] vetorOrdenado, MetricasExecucao metricas)
        {
            this.vetorOrdenado = vetorOrdenado;
            this.metricas = metricas;
        }

        public byte[] getVetorOrdenado()
        {
            return this.vetorOrdenado;
        }

        public MetricasExecucao getMetricas()
        {
            return this.metricas;
        }
    }

    public static ResultadoOrdenacao ordenar(byte[] vetorOriginal, String[] ips, int[] portas, double[] fracoes) throws Exception
    {
        if (vetorOriginal == null || vetorOriginal.length == 0)
        {
            throw new Exception("O vetor original está vazio.");
        }

        int qtdServidores = ips.length;
        long inicioTotal = System.nanoTime();

        // 1. Particionamento proporcional
        long inicioPart = System.nanoTime();
        byte[][] pedacos = particionar(vetorOriginal, fracoes);
        double tempoPartMs = (System.nanoTime() - inicioPart) / 1_000_000.0;

        for (int i = 0; i < qtdServidores; i++)
        {
            LogCliente.info("Pedaço " + (i + 1) + " (" + ips[i] + ":" + portas[i] + "): " + pedacos[i].length + " bytes.");
        }

        Parceiro[] conexoes = new Parceiro[qtdServidores];
        TratadoraDeComunicadoDeDesligamento[] tratadoras = new TratadoraDeComunicadoDeDesligamento[qtdServidores];

        try
        {
            // 2. Abrir e manter conexões com todos os servidores
            for (int i = 0; i < qtdServidores; i++)
            {
                String id = ips[i] + ":" + portas[i];
                conexoes[i] = Main.conectarServidor(ips[i], portas[i]);
                tratadoras[i] = new TratadoraDeComunicadoDeDesligamento(conexoes[i], id);
                tratadoras[i].start();
                LogCliente.info("Conectado ao servidor " + id);
            }

            // 3. Ordenação inicial paralela
            long inicioOrd = System.nanoTime();
            Exception[] errosOrd = new Exception[qtdServidores];
            Thread[] threadsOrd = new Thread[qtdServidores];

            for (int i = 0; i < qtdServidores; i++)
            {
                final int idx = i;
                threadsOrd[i] = new Thread(() ->
                {
                    String id = ips[idx] + ":" + portas[idx];
                    try
                    {
                        conexoes[idx].receba(new PedidoDeOrdenacao(pedacos[idx]));
                        // Libera referência do pedaço enviado para ajudar o GC
                        pedacos[idx] = null;

                        Comunicado resp = conexoes[idx].envie();
                        if (!(resp instanceof OrdenacaoPronta))
                        {
                            throw new Exception("Resposta inesperada na ordenação: " + (resp == null ? "null" : resp.getClass().getName()));
                        }
                        OrdenacaoPronta pronta = (OrdenacaoPronta) resp;
                        LogCliente.info("Ordenação inicial concluída em " + id + " (" + String.format("%.2f", pronta.getTempoNs() / 1_000_000.0) + " ms).");
                    }
                    catch (Exception e)
                    {
                        errosOrd[idx] = new Exception("Erro na ordenação inicial no servidor " + id + ": " + e.getMessage(), e);
                    }
                });
                threadsOrd[i].start();
            }

            for (int i = 0; i < qtdServidores; i++)
            {
                threadsOrd[i].join();
            }

            for (int i = 0; i < qtdServidores; i++)
            {
                if (errosOrd[i] != null)
                {
                    throw errosOrd[i];
                }
            }
            double tempoOrdMs = (System.nanoTime() - inicioOrd) / 1_000_000.0;

            // 4. Merge distribuído em rodadas
            long inicioMerge = System.nanoTime();
            List<Integer> ativos = new ArrayList<>();
            for (int i = 0; i < qtdServidores; i++)
            {
                ativos.add(i);
            }

            int rodada = 1;
            while (ativos.size() > 1)
            {
                int metade = ativos.size() / 2;
                List<Integer> proximosAtivos = new ArrayList<>();
                Thread[] threadsRodada = new Thread[metade];
                Exception[] errosRodada = new Exception[metade];

                LogCliente.info("Iniciando rodada de merge #" + rodada + " com " + ativos.size() + " servidor(es) ativo(s).");

                for (int p = 0; p < metade; p++)
                {
                    final int idxReceptor = ativos.get(p);
                    final int idxDoador = ativos.get(p + metade);
                    final int parIndex = p;
                    proximosAtivos.add(idxReceptor);

                    threadsRodada[p] = new Thread(() ->
                    {
                        String idReceptor = ips[idxReceptor] + ":" + portas[idxReceptor];
                        String idDoador = ips[idxDoador] + ":" + portas[idxDoador];
                        try
                        {
                            // Solicita o resultado do doador (que zera seu buffer interno)
                            conexoes[idxDoador].receba(new PedidoDeResultado());
                            Comunicado respDoador = conexoes[idxDoador].envie();
                            if (!(respDoador instanceof Resultado))
                            {
                                throw new Exception("Esperado Resultado do doador " + idDoador + ", recebido: " + respDoador);
                            }

                            byte[] vetorDoado = ((Resultado) respDoador).getVetorResultante();

                            // Envia ao receptor para mergear com o vetor já armazenado nele
                            conexoes[idxReceptor].receba(new PedidoDeMergeamento(vetorDoado));
                            Comunicado respReceptor = conexoes[idxReceptor].envie();
                            if (!(respReceptor instanceof MergeamentoPronto))
                            {
                                throw new Exception("Esperado MergeamentoPronto do receptor " + idReceptor + ", recebido: " + respReceptor);
                            }

                            MergeamentoPronto mp = (MergeamentoPronto) respReceptor;
                            LogCliente.info("Merge concluído: " + idDoador + " -> " + idReceptor + " em " + String.format("%.2f", mp.getTempoNs() / 1_000_000.0) + " ms.");
                        }
                        catch (Exception e)
                        {
                            errosRodada[parIndex] = new Exception("Falha no merge entre " + idDoador + " e " + idReceptor + ": " + e.getMessage(), e);
                        }
                    });
                    threadsRodada[p].start();
                }

                // Se houver quantidade ímpar, o último servidor segue intacto para a próxima rodada
                if (ativos.size() % 2 == 1)
                {
                    int idxSobra = ativos.get(ativos.size() - 1);
                    proximosAtivos.add(idxSobra);
                    LogCliente.info("Servidor " + ips[idxSobra] + ":" + portas[idxSobra] + " aguardou sem merge nesta rodada (número ímpar).");
                }

                for (int p = 0; p < metade; p++)
                {
                    threadsRodada[p].join();
                }

                for (int p = 0; p < metade; p++)
                {
                    if (errosRodada[p] != null)
                    {
                        throw errosRodada[p];
                    }
                }

                ativos = proximosAtivos;
                rodada++;
            }

            // Buscar resultado final do único servidor restante (apenas UMA vez)
            int idxVencedor = ativos.get(0);
            String idVencedor = ips[idxVencedor] + ":" + portas[idxVencedor];
            LogCliente.info("Solicitando resultado final consolidado ao servidor " + idVencedor);

            conexoes[idxVencedor].receba(new PedidoDeResultado());
            Comunicado respFinal = conexoes[idxVencedor].envie();
            if (!(respFinal instanceof Resultado))
            {
                throw new Exception("Erro ao obter resultado final de " + idVencedor + ": " + respFinal);
            }

            byte[] vetorFinal = ((Resultado) respFinal).getVetorResultante();
            double tempoMergeMs = (System.nanoTime() - inicioMerge) / 1_000_000.0;

            // 5. Conferência de integridade e ordenação
            validarOrdenacao(vetorFinal, vetorOriginal.length);
            double tempoTotalMs = (System.nanoTime() - inicioTotal) / 1_000_000.0;

            LogCliente.info("Conferência final aprovada (" + vetorFinal.length + " elementos ordenados). Tempo total: " + String.format("%.2f", tempoTotalMs) + " ms.");

            return new ResultadoOrdenacao(
                    vetorFinal,
                    new MetricasExecucao(tempoPartMs, tempoOrdMs, tempoMergeMs, tempoTotalMs)
            );
        }
        catch (Exception e)
        {
            LogCliente.erro("Abortando ordenação distribuída (resultado incompleto descartado): " + e.getMessage());
            throw e;
        }
        finally
        {
            // 6. Desconectar ordenadamente todos os servidores
            for (int i = 0; i < qtdServidores; i++)
            {
                if (tratadoras[i] != null)
                {
                    tratadoras[i].encerrarMonitoramento();
                }
                if (conexoes[i] != null)
                {
                    try
                    {
                        conexoes[i].receba(new PedidoParaSair());
                        conexoes[i].adeus();
                    }
                    catch (Exception ignored)
                    {
                    }
                }
            }
        }
    }

    private static byte[][] particionar(byte[] vetor, double[] fracoes)
    {
        int n = fracoes.length;
        byte[][] pedacos = new byte[n][];
        int inicio = 0;

        for (int i = 0; i < n; i++)
        {
            int tamanhoPedaco;
            if (i == n - 1)
            {
                // Último pedaço absorve o restante para evitar perda por arredondamento
                tamanhoPedaco = vetor.length - inicio;
            }
            else
            {
                tamanhoPedaco = (int) Math.round(vetor.length * fracoes[i]);
                if (inicio + tamanhoPedaco > vetor.length)
                {
                    tamanhoPedaco = vetor.length - inicio;
                }
            }

            pedacos[i] = new byte[tamanhoPedaco];
            if (tamanhoPedaco > 0)
            {
                System.arraycopy(vetor, inicio, pedacos[i], 0, tamanhoPedaco);
            }
            inicio += tamanhoPedaco;
        }

        return pedacos;
    }

    private static void validarOrdenacao(byte[] vetor, int tamanhoEsperado) throws Exception
    {
        if (vetor == null || vetor.length != tamanhoEsperado)
        {
            throw new Exception("Tamanho do vetor final divergente. Esperado: " + tamanhoEsperado + ", obtido: " + (vetor == null ? 0 : vetor.length));
        }

        for (int i = 1; i < vetor.length; i++)
        {
            if (vetor[i - 1] > vetor[i])
            {
                throw new Exception("Vetor final não está ordenado no índice " + i + " (" + vetor[i - 1] + " > " + vetor[i] + ").");
            }
        }
    }
}