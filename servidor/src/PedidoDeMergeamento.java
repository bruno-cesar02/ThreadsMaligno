
public class PedidoDeMergeamento extends Comunicado
{
    private final byte[] vetorParaMergear;

    public PedidoDeMergeamento(byte[] vetorParaMergear)
    {
        this.vetorParaMergear = vetorParaMergear;
    }

    public byte[] getVetorParaMergear()
    {
        return this.vetorParaMergear;
    }
}
